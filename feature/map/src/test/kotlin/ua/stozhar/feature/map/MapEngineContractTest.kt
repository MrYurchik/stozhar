package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.stozhar.core.model.GeoPoint
import java.io.File

class MapEngineContractTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun ukraineCenterIsValidAndInsideUkraineBounds() {
        val center = MapDefaults.UkraineCenter
        assertTrue(center.latitude in 44.0..53.0)
        assertTrue(center.longitude in 22.0..41.0)
    }

    @Test
    fun clampZoomRespectsBounds() {
        assertEquals(MapDefaults.MIN_ZOOM, MapDefaults.clampZoom(MapDefaults.MIN_ZOOM - 5))
        assertEquals(MapDefaults.MAX_ZOOM, MapDefaults.clampZoom(MapDefaults.MAX_ZOOM + 5))
        assertEquals(12, MapDefaults.clampZoom(12))
    }

    @Test
    fun panClampedStaysWithinWgs84Bounds() {
        val nearNorthPole = MapDefaults.panClamped(GeoPoint(89.0, 179.0), deltaLat = 10.0, deltaLon = 10.0)
        assertEquals(GeoPoint.MAX_LATITUDE, nearNorthPole.latitude, 0.0)
        assertEquals(GeoPoint.MAX_LONGITUDE, nearNorthPole.longitude, 0.0)

        val nearSouthPole = MapDefaults.panClamped(GeoPoint(-89.0, -179.0), deltaLat = -10.0, deltaLon = -10.0)
        assertEquals(GeoPoint.MIN_LATITUDE, nearSouthPole.latitude, 0.0)
        assertEquals(GeoPoint.MIN_LONGITUDE, nearSouthPole.longitude, 0.0)
    }

    @Test
    fun locatorReturnsNullWhenMapFileIsMissingOrEmpty() {
        val root = tempFolder.newFolder("packs")
        val locator = MapPackLocator(root)
        val expected = File(File(root, MapDefaults.PACK_ID), MapDefaults.MAP_FILE_NAME)

        assertEquals(expected, locator.ukraineMapFile())
        assertNull(locator.findInstalledUkraineMap())

        expected.parentFile?.mkdirs()
        expected.createNewFile()
        assertNull(locator.findInstalledUkraineMap())
    }

    @Test
    fun locatorReturnsFileWhenMapExistsAndIsNonEmpty() {
        val root = tempFolder.newFolder("packs")
        val locator = MapPackLocator(root)
        val target = locator.ukraineMapFile()
        target.parentFile?.mkdirs()
        target.writeBytes(byteArrayOf(1, 2, 3, 4))

        assertNotNull(locator.findInstalledUkraineMap())
        assertEquals(target, locator.findInstalledUkraineMap())
    }

    @Test
    fun locatorRejectsDirectoryAtMapPath() {
        val root = tempFolder.newFolder("packs")
        val locator = MapPackLocator(root)
        locator.ukraineMapFile().mkdirs()

        assertNull(locator.findInstalledUkraineMap())
    }
}
