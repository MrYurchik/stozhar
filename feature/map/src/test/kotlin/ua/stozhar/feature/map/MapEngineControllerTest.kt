package ua.stozhar.feature.map

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GeoPoint
import java.io.File
import kotlin.coroutines.CoroutineContext

class MapEngineControllerTest {
    @Test
    fun loadMapTransitionsIdleToLoadingToMissing() {
        val harness = ControllerHarness(openResult = MapOpenResult.Missing("/tmp/missing.map"))
        assertEquals(MapEngineState.Idle, harness.controller.state.value)

        harness.controller.loadMap(File("/tmp/missing.map"))
        assertEquals(MapEngineState.Loading, harness.controller.state.value)

        harness.drainAll()

        assertEquals(
            MapEngineState.MissingMap("/tmp/missing.map"),
            harness.controller.state.value,
        )
    }

    @Test
    fun loadMapTransitionsToErrorOnCorruptHeader() {
        val expectedError = MapEngineState.Error("invalid magic byte")
        val harness = ControllerHarness(openResult = MapOpenResult.Failed(expectedError))

        harness.controller.loadMap(File("/tmp/corrupt.map"))
        harness.drainAll()

        assertEquals(expectedError, harness.controller.state.value)
    }

    @Test
    fun loadMapWithAttachedViewEmitsReadyOnlyAfterAttachSucceeds() {
        val mapFile = File("/tmp/ukraine.map")
        val harness =
            ControllerHarness(
                openResult = MapOpenResult.Opened(mapFile, FakeHandle("h1")),
                hasView = true,
            )

        harness.controller.loadMap(mapFile)
        // Launch starts on main, dispatches openMap to IO, stays Loading until attach returns.
        harness.mainDispatcher.drain()
        assertEquals(MapEngineState.Loading, harness.controller.state.value)
        harness.ioDispatcher.drain()
        assertEquals(MapEngineState.Loading, harness.controller.state.value)

        harness.mainDispatcher.drain()
        val ready = harness.controller.state.value as MapEngineState.Ready
        assertEquals(mapFile.absolutePath, ready.mapFilePath)
        assertEquals(1, harness.openCalls)
        assertEquals(1, harness.attachCalls)
        assertEquals(0, harness.closedHandles.size)
    }

    @Test
    fun loadMapAttachFailureNeverEmitsReady() {
        val mapFile = File("/tmp/ukraine.map")
        val attachFailure = MapEngineState.Error("cache init failed")
        val harness =
            ControllerHarness(
                openResult = MapOpenResult.Opened(mapFile, FakeHandle("h1")),
                hasView = true,
                attachError = attachFailure,
            )

        harness.controller.loadMap(mapFile)
        harness.drainAll()

        assertEquals(attachFailure, harness.controller.state.value)
    }

    @Test
    fun supersededLoadClosesStaleHandleAndKeepsLatestResult() {
        val firstFile = File("/tmp/first.map")
        val secondFile = File("/tmp/second.map")
        val firstHandle = FakeHandle("first")
        val secondHandle = FakeHandle("second")
        val harness =
            ControllerHarness(
                hasView = true,
                openProvider = { file ->
                    if (file == firstFile) {
                        MapOpenResult.Opened(file, firstHandle)
                    } else {
                        MapOpenResult.Opened(file, secondHandle)
                    }
                },
            )

        harness.controller.loadMap(firstFile)
        harness.mainDispatcher.drain()
        harness.ioDispatcher.drain()
        // Second load starts before the first main-thread continuation runs.
        harness.controller.loadMap(secondFile)
        harness.drainAll()

        assertTrue(firstHandle.closed)
        assertFalse(secondHandle.closed)
        val ready = harness.controller.state.value as MapEngineState.Ready
        assertEquals(secondFile.absolutePath, ready.mapFilePath)
    }

    @Test
    fun releaseCancelsPendingLoadAndResetsToIdle() {
        val mapFile = File("/tmp/ukraine.map")
        val handle = FakeHandle("h1")
        val harness =
            ControllerHarness(
                openResult = MapOpenResult.Opened(mapFile, handle),
                hasView = true,
            )

        harness.controller.loadMap(mapFile)
        harness.mainDispatcher.drain()
        harness.ioDispatcher.drain()
        harness.controller.release()
        harness.drainAll()

        assertTrue(handle.closed)
        assertEquals(MapEngineState.Idle, harness.controller.state.value)
        assertTrue(harness.destroyCalls >= 1)
    }

    @Test
    fun zoomPanThemeAndReleaseBehaveDeterministically() {
        val mapFile = File("/tmp/ukraine.map")
        val harness =
            ControllerHarness(
                openResult = MapOpenResult.Opened(mapFile, FakeHandle("h1")),
                hasView = false,
            )

        harness.controller.loadMap(mapFile)
        harness.drainAll()

        harness.controller.setZoom(MapDefaults.MAX_ZOOM + 10)
        val maxZoomState = harness.controller.state.value as MapEngineState.Ready
        assertEquals(MapDefaults.MAX_ZOOM, maxZoomState.position.zoomLevel)

        harness.controller.setZoom(maxZoomState.position.zoomLevel - 1)
        val zoomedOut = harness.controller.state.value as MapEngineState.Ready
        assertEquals(MapDefaults.MAX_ZOOM - 1, zoomedOut.position.zoomLevel)

        val pannedCenter = MapDefaults.panClamped(GeoPoint(50.45, 30.52), deltaLat = 1.0, deltaLon = -1.0)
        harness.controller.setCenter(pannedCenter)
        val panned = (harness.controller.state.value as MapEngineState.Ready).position.center
        assertEquals(51.45, panned.latitude, 1e-6)
        assertEquals(29.52, panned.longitude, 1e-6)

        harness.controller.setTheme(MapTheme.LIGHT)
        assertEquals(MapTheme.LIGHT, (harness.controller.state.value as MapEngineState.Ready).theme)
        assertEquals(listOf(MapTheme.LIGHT), harness.appliedThemes)

        harness.controller.release()
        assertEquals(MapEngineState.Idle, harness.controller.state.value)
    }

    @Test
    fun attachActiveMapIfPresentAttachesRetainedHandleWithoutLoadingOrReopening() {
        val mapFile = File("/tmp/ukraine.map")
        val handle = FakeHandle("h1")
        val harness =
            ControllerHarness(
                openResult = MapOpenResult.Opened(mapFile, handle),
                hasView = false,
            )

        harness.controller.loadMap(mapFile)
        harness.drainAll()
        assertTrue(harness.controller.state.value is MapEngineState.Ready)
        assertEquals(1, harness.openCalls)
        assertEquals(0, harness.attachCalls)
        assertFalse(handle.closed)

        val transitions = mutableListOf<MapEngineState>()
        val collector =
            CoroutineScope(Dispatchers.Unconfined).launch {
                harness.controller.state.collect { transitions.add(it) }
            }
        try {
            harness.hasView = true
            harness.controller.attachActiveMapIfPresent()
            harness.drainAll()
        } finally {
            collector.cancel()
        }

        assertFalse(transitions.any { it is MapEngineState.Loading })
        assertEquals(1, harness.openCalls)
        assertEquals(1, harness.attachCalls)
        assertFalse(handle.closed)
        assertEquals(mapFile.absolutePath, (harness.controller.state.value as MapEngineState.Ready).mapFilePath)

        // Calling again with no retained handle must neither re-open nor emit Loading.
        harness.controller.attachActiveMapIfPresent()
        assertEquals(1, harness.openCalls)
        assertEquals(1, harness.attachCalls)
        assertTrue(harness.controller.state.value is MapEngineState.Ready)
    }

    @Test
    fun attachActiveMapIfPresentSetsErrorAndCleansUpOnFailure() {
        val mapFile = File("/tmp/ukraine.map")
        val attachFailure = MapEngineState.Error("layer init failed")
        val harness =
            ControllerHarness(
                openResult = MapOpenResult.Opened(mapFile, FakeHandle("h1")),
                hasView = false,
                attachError = attachFailure,
            )

        harness.controller.loadMap(mapFile)
        harness.drainAll()
        assertTrue(harness.controller.state.value is MapEngineState.Ready)

        harness.hasView = true
        harness.controller.attachActiveMapIfPresent()

        assertEquals(attachFailure, harness.controller.state.value)
        assertEquals(1, harness.openCalls)
        assertEquals(1, harness.attachCalls)
        assertTrue(harness.destroyCalls >= 1)
    }

    @Test
    fun releaseAndSupersededLoadCloseRetainedUnattachedHandle() {
        val firstFile = File("/tmp/first.map")
        val secondFile = File("/tmp/second.map")
        val firstHandle = FakeHandle("first")
        val secondHandle = FakeHandle("second")
        val harness =
            ControllerHarness(
                hasView = false,
                openProvider = { file ->
                    if (file == firstFile) {
                        MapOpenResult.Opened(file, firstHandle)
                    } else {
                        MapOpenResult.Opened(file, secondHandle)
                    }
                },
            )

        harness.controller.loadMap(firstFile)
        harness.drainAll()
        assertFalse(firstHandle.closed)

        // Superseded load must close the unattached retained handle.
        harness.controller.loadMap(secondFile)
        assertTrue(firstHandle.closed)
        harness.drainAll()
        assertFalse(secondHandle.closed)

        // Release must close the unattached retained handle.
        harness.controller.release()
        assertTrue(secondHandle.closed)
        assertEquals(MapEngineState.Idle, harness.controller.state.value)
    }

    private data class FakeHandle(
        val id: String,
        var closed: Boolean = false,
    )

    private class QueueDispatcher : CoroutineDispatcher() {
        private val tasks = ArrayDeque<Runnable>()

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            tasks.addLast(block)
        }

        fun hasPending(): Boolean = tasks.isNotEmpty()

        fun drain() {
            while (tasks.isNotEmpty()) {
                tasks.removeFirst().run()
            }
        }
    }

    private class ControllerHarness(
        openResult: MapOpenResult<FakeHandle>? = null,
        var hasView: Boolean = false,
        attachError: MapEngineState.Error? = null,
        openProvider: ((File) -> MapOpenResult<FakeHandle>)? = null,
    ) {
        val ioDispatcher = QueueDispatcher()
        val mainDispatcher = QueueDispatcher()
        var openCalls = 0
        var attachCalls = 0
        var destroyCalls = 0
        val closedHandles = mutableListOf<FakeHandle>()
        val appliedThemes = mutableListOf<MapTheme>()

        private val backend =
            object : MapEngineBackend<FakeHandle> {
                override fun openMap(mapFile: File): MapOpenResult<FakeHandle> {
                    openCalls += 1
                    return openProvider?.invoke(mapFile) ?: checkNotNull(openResult)
                }

                override fun closeHandle(handle: FakeHandle) {
                    handle.closed = true
                    closedHandles.add(handle)
                }

                override fun hasAttachedView(): Boolean = hasView

                override fun attachHandle(
                    handle: FakeHandle,
                    theme: MapTheme,
                ): MapEngineState.Error? {
                    attachCalls += 1
                    return attachError
                }

                override fun destroyLayer() {
                    destroyCalls += 1
                }

                override fun setCameraCenter(point: GeoPoint) = Unit

                override fun setCameraZoom(zoomLevel: Int) = Unit

                override fun applyTheme(theme: MapTheme) {
                    appliedThemes.add(theme)
                }
            }

        val controller =
            MapEngineStateController(
                minZoomLevel = MapDefaults.MIN_ZOOM,
                maxZoomLevel = MapDefaults.MAX_ZOOM,
                initialTheme = MapTheme.DARK,
                backend = backend,
                ioDispatcher = ioDispatcher,
                mainDispatcher = mainDispatcher,
            )

        fun drainAll() {
            while (mainDispatcher.hasPending() || ioDispatcher.hasPending()) {
                mainDispatcher.drain()
                ioDispatcher.drain()
            }
        }
    }
}
