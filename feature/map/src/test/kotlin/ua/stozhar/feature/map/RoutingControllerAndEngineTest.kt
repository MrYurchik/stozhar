package ua.stozhar.feature.map

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.stozhar.core.model.GeoPoint
import java.io.File

class RoutingControllerAndEngineTest {
    @get:Rule
    val tempDir = TemporaryFolder()

    private val kyivStart = GeoPoint(latitude = 50.4501, longitude = 30.5234)
    private val kyivEnd = GeoPoint(latitude = 50.4402, longitude = 30.5174)
    private val lvivPoint = GeoPoint(latitude = 49.8397, longitude = 24.0297)

    @Test
    fun controllerHandlesProfileSelectionTapPickingSwapAndClear() {
        val controller = RoutingController()
        assertEquals(RouteProfile.FOOT, controller.state.value.profile)
        assertFalse(controller.handleMapTap(kyivStart))

        controller.setPickTarget(RoutePointTarget.START)
        assertTrue(controller.handleMapTap(kyivStart))
        assertEquals(kyivStart, controller.state.value.start)
        assertNull(controller.state.value.pickTarget)

        controller.setPickTarget(RoutePointTarget.END)
        controller.setPickTarget(RoutePointTarget.END)
        assertNull(controller.state.value.pickTarget)

        controller.setEnd(kyivEnd)
        controller.setStatus(
            RouteStatus.Ready(
                ComputedRoute(
                    profile = RouteProfile.FOOT,
                    start = kyivStart,
                    end = kyivEnd,
                    points = listOf(kyivStart, kyivEnd),
                    distanceMeters = 1200.0,
                    durationSeconds = 900L,
                    ascentMeters = 12.0,
                    usedTiles = listOf("E30_N50"),
                ),
            ),
        )
        controller.setProfile(RouteProfile.CAR)
        assertEquals(RouteProfile.CAR, controller.state.value.profile)
        assertEquals(RouteStatus.Idle, controller.state.value.status)

        controller.swapEndpoints()
        assertEquals(kyivEnd, controller.state.value.start)
        assertEquals(kyivStart, controller.state.value.end)

        controller.clearRoute()
        assertNull(controller.state.value.start)
        assertNull(controller.state.value.end)
        assertEquals(RouteStatus.Idle, controller.state.value.status)
    }

    @Test
    fun engineReportsClearMissingSegmentErrorWithExpectedPackPath() =
        runBlocking {
            val packsRoot = tempDir.newFolder("packs")
            val locator = RoutePackLocator(packsRoot)
            val engine =
                BRouterEngine(
                    segmentDirProvider = locator::segmentsDir,
                    profilesDirProvider = locator::profilesDir,
                    tileLocator = locator,
                )

            val result = engine.calculateRoute(kyivStart, lvivPoint, RouteProfile.FOOT)
            assertTrue(result is RouteStatus.MissingSegment)
            val missing = result as RouteStatus.MissingSegment
            assertEquals(
                listOf("E20_N45", "E25_N45", "E30_N45", "E20_N50", "E25_N50", "E30_N50"),
                missing.missingTileNames,
            )
            assertTrue(missing.expectedPaths.any { it.endsWith("routes-e30-n50/E30_N50.rd5") })
        }

    @Test
    fun engineReportsErrorWhenProfileAssetsAreMissing() =
        runBlocking {
            val packsRoot = tempDir.newFolder("packs")
            val locator = RoutePackLocator(packsRoot)
            val kyivTile = BRouterTiles.tileForName("E30_N50")!!
            locator.tileFile(kyivTile).apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3, 4))
            }
            locator.prepareSegmentDir()
            val engine =
                BRouterEngine(
                    segmentDirProvider = locator::segmentsDir,
                    profilesDirProvider = locator::profilesDir,
                    tileLocator = locator,
                )

            val result = engine.calculateRoute(kyivStart, kyivEnd, RouteProfile.CAR)
            assertTrue(result is RouteStatus.Error)
            val error = result as RouteStatus.Error
            assertTrue(error.message.contains("Missing routing profile assets"))
        }

    @Test
    fun engineRoutesBetweenKyivPointsWhenRealSegmentIsProvided() =
        runBlocking {
            val segmentPath = System.getProperty("stozhar.test.rd5")
            assumeTrue("No real .rd5 segment supplied", !segmentPath.isNullOrBlank())
            val realSegment = File(segmentPath!!)
            assumeTrue("Real .rd5 segment does not exist", realSegment.isFile && realSegment.length() > 0L)

            val packsRoot = tempDir.newFolder("packs")
            val locator = RoutePackLocator(packsRoot)
            val kyivTile = BRouterTiles.tileForName("E30_N50")!!
            locator.tileFile(kyivTile).apply {
                parentFile?.mkdirs()
                realSegment.copyTo(this, overwrite = true)
            }
            locator.prepareSegmentDir()
            val profilesDir = locator.profilesDir().apply { mkdirs() }
            val assetsDir = File("src/main/assets/brouter")
            RoutingDefaults.BUNDLED_ASSETS.forEach { fileName ->
                File(assetsDir, fileName).copyTo(File(profilesDir, fileName), overwrite = true)
            }
            val engine =
                BRouterEngine(
                    segmentDirProvider = locator::segmentsDir,
                    profilesDirProvider = locator::profilesDir,
                    tileLocator = locator,
                )

            val footResult = engine.calculateRoute(kyivStart, kyivEnd, RouteProfile.FOOT)
            assertTrue("Expected Ready foot route, got $footResult", footResult is RouteStatus.Ready)
            val footRoute = (footResult as RouteStatus.Ready).route
            assertTrue(footRoute.points.size >= 2)
            assertTrue(footRoute.distanceMeters > 500.0)
            assertEquals(listOf("E30_N50"), footRoute.usedTiles)

            val carResult = engine.calculateRoute(kyivStart, kyivEnd, RouteProfile.CAR)
            assertTrue("Expected Ready car route, got $carResult", carResult is RouteStatus.Ready)
            val carRoute = (carResult as RouteStatus.Ready).route
            assertTrue(carRoute.points.size >= 2)
            assertTrue(carRoute.distanceMeters > 500.0)
            assertEquals(listOf("E30_N50"), carRoute.usedTiles)
        }
}
