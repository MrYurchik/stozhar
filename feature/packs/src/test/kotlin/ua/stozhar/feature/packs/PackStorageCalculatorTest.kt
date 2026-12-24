package ua.stozhar.feature.packs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PackStorageCalculatorTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `missing directory reports zero bytes`() {
        val missing = File(tempFolder.root, "does-not-exist")
        assertEquals(0L, PackStorageCalculator.directorySizeBytes(missing))
    }

    @Test
    fun `nested files are summed accurately`() {
        val root = tempFolder.newFolder("packs")
        val mapDir = File(root, "map-ukraine").apply { mkdirs() }
        File(mapDir, "ukraine.map").writeBytes(ByteArray(1200))
        val nested = File(mapDir, "cache").apply { mkdirs() }
        File(nested, "tile.part").writeBytes(ByteArray(300))

        val sizes = PackStorageCalculator.sizesByPackId(root, listOf("map-ukraine", "poi-ukraine"))

        assertEquals(1500L, sizes["map-ukraine"])
        assertEquals(0L, sizes["poi-ukraine"])
        assertEquals(1500L, PackStorageCalculator.totalUsedBytes(sizes))
    }

    @Test
    fun `free space walks up to existing ancestor`() {
        val nonExistentChild = File(tempFolder.root, "a/b/c")
        assertTrue(PackStorageCalculator.freeSpaceBytes(nonExistentChild) > 0L)
    }
}
