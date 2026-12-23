package ua.stozhar.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DownloadStorageTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val storage by lazy { DownloadStorage(File(temporaryFolder.root, "packs")) }
    private val spec by lazy { DownloadSpecTestFixtures.spec() }

    @Test
    fun `lays out target part and backup in the pack directory`() {
        assertEquals(File(temporaryFolder.root, "packs/map-ukraine"), storage.packDir(spec.packId))
        assertEquals(File(temporaryFolder.root, "packs/map-ukraine/ukraine.map"), storage.targetFile(spec))
        assertEquals(File(temporaryFolder.root, "packs/map-ukraine/ukraine.map.part"), storage.partFile(spec))
        assertEquals(File(temporaryFolder.root, "packs/map-ukraine/ukraine.map.old"), storage.backupFile(spec))
    }

    @Test
    fun `reports part size and deletes the part file`() {
        assertEquals(0L, storage.partSize(spec))
        assertTrue(storage.deletePart(spec))
        val part = storage.partFile(spec)
        part.parentFile?.mkdirs()
        part.writeBytes(ByteArray(17))
        assertEquals(17L, storage.partSize(spec))
        assertTrue(storage.deletePart(spec))
        assertFalse(part.exists())
        assertEquals(0L, storage.partSize(spec))
    }
}

/** Shared fixtures for downloader tests. */
internal object DownloadSpecTestFixtures {
    @Suppress("LongParameterList")
    fun spec(
        url: String = "https://download.mapsforge.org/maps/v5/europe/ukraine.map",
        mirrors: List<String> = emptyList(),
        validator: String? = "\"etag-1\"",
        expectedSha256: String? = null,
        expectedSizeBytes: Long? = null,
        fileName: String = "ukraine.map",
    ): DownloadSpec =
        DownloadSpec(
            packId = "map-ukraine",
            sourceId = "mapsforge-map-ukraine",
            url = url,
            mirrors = mirrors,
            fileName = fileName,
            versionValue = "etag-1",
            validator = validator,
            expectedSha256 = expectedSha256,
            expectedSizeBytes = expectedSizeBytes,
        )
}
