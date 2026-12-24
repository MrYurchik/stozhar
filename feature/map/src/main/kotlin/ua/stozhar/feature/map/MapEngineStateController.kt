package ua.stozhar.feature.map

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.stozhar.core.model.GeoPoint
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/** Result of validating and opening a local map file on an I/O dispatcher. */
internal sealed interface MapOpenResult<out Handle> {
    data class Opened<Handle>(
        val file: File,
        val handle: Handle,
    ) : MapOpenResult<Handle>

    data class Missing(
        val expectedPath: String,
    ) : MapOpenResult<Nothing>

    data class Failed(
        val error: MapEngineState.Error,
    ) : MapOpenResult<Nothing>
}

/** Platform hooks used by [MapEngineStateController]. */
internal interface MapEngineBackend<Handle> {
    fun openMap(mapFile: File): MapOpenResult<Handle>

    fun closeHandle(handle: Handle)

    fun hasAttachedView(): Boolean

    fun attachHandle(
        handle: Handle,
        theme: MapTheme,
    ): MapEngineState.Error?

    fun destroyLayer()

    fun setCameraCenter(point: GeoPoint)

    fun setCameraZoom(zoomLevel: Int)

    fun applyTheme(theme: MapTheme)
}

/**
 * Engine-independent state machine for [MapEngine] implementations.
 *
 * Keeps all file checks and handle opening off the Main thread, guards against
 * out-of-order completions from concurrent [loadMap] or [release] calls via a
 * monotonic generation counter, and emits [MapEngineState.Ready] only after layer
 * attachment succeeds when a view is attached.
 */
internal class MapEngineStateController<Handle>(
    val minZoomLevel: Int,
    val maxZoomLevel: Int,
    initialTheme: MapTheme,
    private val backend: MapEngineBackend<Handle>,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    private val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
    private val loadGeneration = AtomicLong(0L)
    private var loadJob: Job? = null

    private val _state = MutableStateFlow<MapEngineState>(MapEngineState.Idle)
    val state: StateFlow<MapEngineState> = _state.asStateFlow()

    private var currentTheme: MapTheme = initialTheme
    private var currentPosition: MapCameraPosition =
        MapCameraPosition(center = MapDefaults.UkraineCenter, zoomLevel = MapDefaults.DEFAULT_ZOOM)
    private var activeMapFile: File? = null
    private var retainedHandle: Handle? = null

    fun loadMap(mapFile: File) {
        val generation = loadGeneration.incrementAndGet()
        loadJob?.cancel()
        loadJob = null
        retainedHandle?.let { stale ->
            retainedHandle = null
            backend.closeHandle(stale)
        }
        _state.value = MapEngineState.Loading
        loadJob =
            scope.launch {
                var unownedHandle: Handle? = null
                try {
                    val openResult =
                        withContext(ioDispatcher) {
                            val result = backend.openMap(mapFile)
                            if (result is MapOpenResult.Opened) {
                                if (loadGeneration.get() != generation) {
                                    backend.closeHandle(result.handle)
                                    return@withContext null
                                }
                                unownedHandle = result.handle
                            }
                            result
                        } ?: return@launch
                    if (loadGeneration.get() != generation || !isActive) {
                        return@launch
                    }
                    unownedHandle = null
                    applyOpenResult(openResult)
                } finally {
                    val handleToClose = unownedHandle
                    unownedHandle = null
                    if (handleToClose != null) {
                        withContext(NonCancellable + ioDispatcher) {
                            backend.closeHandle(handleToClose)
                        }
                    }
                }
            }
    }

    /**
     * Synchronously attaches a retained unattached map handle to a newly
     * attached view without emitting [MapEngineState.Loading] or re-opening
     * the map file.
     */
    fun attachActiveMapIfPresent() {
        val file = activeMapFile
        val handle = retainedHandle
        if (file != null && handle != null && backend.hasAttachedView()) {
            retainedHandle = null
            val attachError = backend.attachHandle(handle, currentTheme)
            if (attachError != null) {
                activeMapFile = null
                backend.destroyLayer()
                _state.value = attachError
            } else {
                _state.value = readyState(file, currentPosition, currentTheme)
            }
        }
    }

    fun onViewPositionChanged(
        center: GeoPoint,
        zoomLevel: Int,
    ) {
        val clampedZoom = MapDefaults.clampZoom(zoomLevel, minZoomLevel, maxZoomLevel)
        if (center != currentPosition.center || clampedZoom != currentPosition.zoomLevel) {
            currentPosition = MapCameraPosition(center = center, zoomLevel = clampedZoom)
            emitReadyIfReady()
        }
    }

    val cameraPosition: MapCameraPosition
        get() = currentPosition

    fun setCenter(point: GeoPoint) {
        currentPosition = currentPosition.copy(center = point)
        backend.setCameraCenter(point)
        emitReadyIfReady()
    }

    fun setZoom(zoomLevel: Int) {
        val clamped = MapDefaults.clampZoom(zoomLevel, minZoomLevel, maxZoomLevel)
        currentPosition = currentPosition.copy(zoomLevel = clamped)
        backend.setCameraZoom(clamped)
        emitReadyIfReady()
    }

    fun setTheme(theme: MapTheme) {
        if (currentTheme == theme) return
        currentTheme = theme
        backend.applyTheme(theme)
        emitReadyIfReady()
    }

    fun cancelPendingLoad() {
        loadGeneration.incrementAndGet()
        loadJob?.cancel()
        loadJob = null
    }

    fun release() {
        cancelPendingLoad()
        retainedHandle?.let { stale ->
            retainedHandle = null
            backend.closeHandle(stale)
        }
        backend.destroyLayer()
        activeMapFile = null
        _state.value = MapEngineState.Idle
    }

    private fun applyOpenResult(result: MapOpenResult<Handle>) {
        retainedHandle?.let { stale ->
            retainedHandle = null
            backend.closeHandle(stale)
        }
        when (result) {
            is MapOpenResult.Missing -> {
                activeMapFile = null
                backend.destroyLayer()
                _state.value = MapEngineState.MissingMap(expectedPath = result.expectedPath)
            }

            is MapOpenResult.Failed -> {
                activeMapFile = null
                backend.destroyLayer()
                _state.value = result.error
            }

            is MapOpenResult.Opened -> {
                currentPosition =
                    currentPosition.copy(
                        zoomLevel = MapDefaults.clampZoom(currentPosition.zoomLevel, minZoomLevel, maxZoomLevel),
                    )
                retainedHandle = result.handle
                activeMapFile = result.file
                if (backend.hasAttachedView()) {
                    attachActiveMapIfPresent()
                } else {
                    _state.value = readyState(result.file, currentPosition, currentTheme)
                }
            }
        }
    }

    private fun emitReadyIfReady() {
        val file = activeMapFile ?: return
        if (_state.value is MapEngineState.Ready) {
            _state.value = readyState(file, currentPosition, currentTheme)
        }
    }
}

private fun readyState(
    mapFile: File,
    position: MapCameraPosition,
    theme: MapTheme,
): MapEngineState.Ready =
    MapEngineState.Ready(
        position = position,
        mapFilePath = mapFile.absolutePath,
        theme = theme,
    )
