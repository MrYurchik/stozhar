package ua.stozhar.core.download

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class AtomicReplaceTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val packDir: File by lazy { File(temporaryFolder.root, "map-ukraine").apply { mkdirs() } }

    @Test
    fun `replaces an existing version with the verified part file`() {
        val target = File(packDir, "ukraine.map").apply { writeBytes("old".toByteArray()) }
        val part = File(packDir, "ukraine.map.part").apply { writeBytes("new".toByteArray()) }

        AtomicReplace.replace(part, target)

        assertArrayEquals("new".toByteArray(), target.readBytes())
        assertFalse(part.exists())
        assertFalse(File(packDir, "ukraine.map.old").exists())
    }

    @Test
    fun `installs the first version when no target exists`() {
        val target = File(packDir, "ukraine.map")
        val part = File(packDir, "ukraine.map.part").apply { writeBytes("first".toByteArray()) }

        AtomicReplace.replace(part, target)

        assertArrayEquals("first".toByteArray(), target.readBytes())
        assertFalse(part.exists())
    }

    @Test
    fun `keeps the old version intact when the part file is missing`() {
        val target = File(packDir, "ukraine.map").apply { writeBytes("old".toByteArray()) }
        val missingPart = File(packDir, "ukraine.map.part")

        assertThrows(IOException::class.java) { AtomicReplace.replace(missingPart, target) }

        assertArrayEquals("old".toByteArray(), target.readBytes())
    }

    @Test
    fun `rejects a part file from another directory without touching the target`() {
        val target = File(packDir, "ukraine.map").apply { writeBytes("old".toByteArray()) }
        val otherDir = File(temporaryFolder.root, "other").apply { mkdirs() }
        val part = File(otherDir, "ukraine.map.part").apply { writeBytes("new".toByteArray()) }

        assertThrows(IOException::class.java) { AtomicReplace.replace(part, target) }

        assertArrayEquals("old".toByteArray(), target.readBytes())
        assertTrue(part.exists())
        assertEquals("new", part.readText())
    }

    @Test
    fun `staged fallback keeps the old version when the move fails`() {
        val target = File(packDir, "ukraine.map").apply { writeBytes("old".toByteArray()) }
        val part = File(packDir, "ukraine.map.part").apply { writeBytes("new".toByteArray()) }
        val backup = File(packDir, "ukraine.map.old")
        // A non-empty directory at the backup path makes the backup step fail
        // before the target is touched.
        backup.mkdirs()
        File(backup, "keep").writeText("x")

        assertThrows(IOException::class.java) { AtomicReplace.stagedReplace(part, target, backup) }

        assertArrayEquals("old".toByteArray(), target.readBytes())
        assertTrue(part.exists())
    }
}
