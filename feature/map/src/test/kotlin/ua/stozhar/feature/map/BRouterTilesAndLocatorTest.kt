package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.stozhar.core.model.GeoPoint
import java.io.File
import java.nio.file.Files

class BRouterTilesAndLocatorTest {
    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun ukraineCatalogContainsAllFifteenExpectedTiles() {
        assertEquals(15, BRouterTiles.ukraineTiles.size)
        val packIds = BRouterTiles.ukraineTiles.map { it.packId }.toSet()
        assertTrue("routes-e20-n50" in packIds)
        assertTrue("routes-e30-n50" in packIds)
        assertTrue("routes-e40-n50" in packIds)
        assertTrue("routes-e20-n40" in packIds)
        assertTrue("routes-e40-n40" in packIds)
    }

    @Test
    fun tileLookupResolvesKyivLvivAndOutsideUkraine() {
        val kyiv = GeoPoint(latitude = 50.4501, longitude = 30.5234)
        val lviv = GeoPoint(latitude = 49.8397, longitude = 24.0297)
        val london = GeoPoint(latitude = 51.5074, longitude = -0.1278)

        assertEquals("E30_N50", BRouterTiles.tileNameFor(kyiv))
        assertEquals("routes-e30-n50", BRouterTiles.tileFor(kyiv)?.packId)
        assertEquals("E20_N45", BRouterTiles.tileNameFor(lviv))
        assertEquals("routes-e20-n45", BRouterTiles.tileFor(lviv)?.packId)
        assertEquals("W5_N50", BRouterTiles.tileNameFor(london))
        assertNull(BRouterTiles.tileFor(london))
    }

    @Test
    fun requiredTileNamesCoversBoundingRectangleBetweenEndpoints() {
        val kyiv = GeoPoint(latitude = 50.4501, longitude = 30.5234)
        val kyivSouth = GeoPoint(latitude = 50.4000, longitude = 30.6000)
        val lviv = GeoPoint(latitude = 49.8397, longitude = 24.0297)

        assertEquals(listOf("E30_N50"), BRouterTiles.requiredTileNames(kyiv, kyivSouth))

        val crossUkraine = BRouterTiles.requiredTileNames(kyiv, lviv)
        assertEquals(
            listOf("E20_N45", "E25_N45", "E30_N45", "E20_N50", "E25_N50", "E30_N50"),
            crossUkraine,
        )
    }

    @Test
    fun locatorIgnoresEmptyFilesAndSynchronizesSymlinks() {
        val packsRoot = tempDir.newFolder("packs")
        val locator = RoutePackLocator(packsRoot)
        val kyivTile = BRouterTiles.tileForName("E30_N50")
        val lvivTile = BRouterTiles.tileForName("E20_N45")
        assertNotNull(kyivTile)
        assertNotNull(lvivTile)
        kyivTile!!
        lvivTile!!

        val kyivFile =
            locator.tileFile(kyivTile).apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3))
            }
        val lvivFile =
            locator.tileFile(lvivTile).apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf())
            }

        assertTrue(locator.isTileInstalled("E30_N50"))
        assertFalse(locator.isTileInstalled("E20_N45"))
        assertEquals(listOf("E20_N45"), locator.missingTileNames(listOf("E30_N50", "E20_N45")))
        assertEquals(listOf(kyivTile), locator.installedTiles())

        val segDir = locator.prepareSegmentDir()
        val kyivLink = File(segDir, "E30_N50.rd5")
        val lvivLink = File(segDir, "E20_N45.rd5")
        assertTrue(kyivLink.exists())
        assertFalse(lvivLink.exists())

        // Adding Lviv and removing Kyiv should update the flat directory cleanly.
        lvivFile.writeBytes(byteArrayOf(4, 5, 6))
        kyivFile.delete()
        locator.prepareSegmentDir()

        assertTrue(lvivLink.exists())
        assertFalse(kyivLink.exists() || Files.isSymbolicLink(kyivLink.toPath()))
    }
}
