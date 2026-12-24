package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PoiPackLocatorTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun resolvesPackAndMarkerPathsFromSourcesRegistry() {
        val root = tempFolder.newFolder("packs")
        val locator = PoiPackLocator(root)

        assertEquals(File(File(root, "poi-ukraine"), "ukraine.poi"), locator.ukrainePoiFile())
        assertEquals(File(File(root, "poi-ukraine"), ".poi-import-marker"), locator.importMarkerFile())
        assertEquals("poi-ukraine", PoiDefaults.PACK_ID)
        assertEquals("ukraine.poi", PoiDefaults.PACK_FILE_NAME)
    }

    @Test
    fun returnsNullWhenPackIsMissingOrEmpty() {
        val root = tempFolder.newFolder("packs")
        val locator = PoiPackLocator(root)

        assertNull(locator.findInstalledPoiPack())

        val expected = locator.ukrainePoiFile()
        expected.parentFile?.mkdirs()
        expected.createNewFile()
        assertNull(locator.findInstalledPoiPack())
    }

    @Test
    fun returnsPackWhenPresentAndNonEmpty() {
        val root = tempFolder.newFolder("packs")
        val locator = PoiPackLocator(root)
        val target = locator.ukrainePoiFile()
        target.parentFile?.mkdirs()
        target.writeBytes(byteArrayOf(1, 2, 3))

        assertNotNull(locator.findInstalledPoiPack())
        assertEquals(target, locator.findInstalledPoiPack())
    }

    @Test
    fun formatsKilometersWithUkrainianDecimalComma() {
        assertEquals("2,4", formatDistanceKilometers(2_400.0))
        assertEquals("0,8", formatDistanceKilometers(800.0))
        assertEquals("10,0", formatDistanceKilometers(10_000.0))
    }
}
