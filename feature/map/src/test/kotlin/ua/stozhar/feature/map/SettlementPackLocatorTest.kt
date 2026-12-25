package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettlementPackLocatorTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `resolves expected geonames pack path and ignores empty files`() {
        val root = tempFolder.newFolder("packs")
        val locator = SettlementPackLocator(root)
        val expected = File(File(root, "settlements-ukraine"), "UA.zip")

        assertEquals(expected, locator.ukraineZipFile())
        assertNull(locator.findInstalledPack())

        expected.parentFile!!.mkdirs()
        expected.createNewFile()
        assertNull(locator.findInstalledPack())

        expected.writeBytes(byteArrayOf(1, 2, 3))
        assertNotNull(locator.findInstalledPack())
    }
}
