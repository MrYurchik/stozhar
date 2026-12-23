package ua.stozhar.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.PackVersion

class DownloadSpecTest {
    @Suppress("LongParameterList")
    private fun spec(
        packId: String = "map-ukraine",
        url: String = "https://download.mapsforge.org/maps/v5/europe/ukraine.map",
        mirrors: List<String> = emptyList(),
        fileName: String = "ukraine.map",
        versionValue: String = "3417f621-65c30ce9c8d16",
        validator: String? = "\"3417f621-65c30ce9c8d16\"",
        expectedSha256: String? = null,
        expectedSizeBytes: Long? = 873985569L,
    ): DownloadSpec =
        DownloadSpec(
            packId = packId,
            sourceId = "mapsforge-map-ukraine",
            url = url,
            mirrors = mirrors,
            fileName = fileName,
            versionValue = versionValue,
            validator = validator,
            expectedSha256 = expectedSha256,
            expectedSizeBytes = expectedSizeBytes,
        )

    @Test
    fun `builds spec from a source version`() {
        val version =
            PackVersion(
                value = "commit-sha",
                sizeBytes = 1834426016L,
                sha256 = "a".repeat(64),
            )
        val result =
            DownloadSpec
                .fromVersion(
                    packId = "ai-model-small",
                    sourceId = "huggingface-qwen3-1-7b",
                    url = "https://huggingface.co/Qwen/Qwen3-1.7B-GGUF/resolve/abc/Qwen3-1.7B-Q8_0.gguf",
                    fileName = "Qwen3-1.7B-Q8_0.gguf",
                    version = version,
                ).copy(
                    mirrors = listOf("https://mirror.example/model.gguf"),
                    validator = "\"abc\"",
                )

        assertEquals("commit-sha", result.versionValue)
        assertEquals(version.sha256, result.expectedSha256)
        assertEquals(1834426016L, result.expectedSizeBytes)
        assertEquals("\"abc\"", result.validator)
        assertTrue(result.hasChecksum)
    }

    @Test
    fun `candidate urls put primary first and drop duplicates`() {
        val result =
            spec(
                mirrors =
                    listOf(
                        "https://ftp-stud.hs-esslingen.de/pub/Mirrors/download.mapsforge.org/" +
                            "maps/v5/europe/ukraine.map",
                        "https://download.mapsforge.org/maps/v5/europe/ukraine.map",
                    ),
            )
        assertEquals(
            listOf(
                "https://download.mapsforge.org/maps/v5/europe/ukraine.map",
                "https://ftp-stud.hs-esslingen.de/pub/Mirrors/download.mapsforge.org/" +
                    "maps/v5/europe/ukraine.map",
            ),
            result.candidateUrls,
        )
    }

    @Test
    fun `rejects pack ids that could escape the storage directory`() {
        listOf("../escape", "a/b", "", ".hidden/..", "pack id").forEach { packId ->
            assertThrows("packId '$packId' must be rejected", IllegalArgumentException::class.java) {
                spec(packId = packId)
            }
        }
    }

    @Test
    fun `rejects unsafe file names`() {
        listOf("", ".", "..", "dir/file", "dir\\file", "bad\u0000name").forEach { fileName ->
            assertThrows("fileName '$fileName' must be rejected", IllegalArgumentException::class.java) {
                spec(fileName = fileName)
            }
        }
    }

    @Test
    fun `rejects non http urls and blank identities`() {
        assertThrows(IllegalArgumentException::class.java) { spec(url = "ftp://example.org/file") }
        assertThrows(IllegalArgumentException::class.java) { spec(mirrors = listOf("file:///tmp/file")) }
        assertThrows(IllegalArgumentException::class.java) { spec(versionValue = " ") }
        assertThrows(IllegalArgumentException::class.java) { spec(validator = " ") }
    }

    @Test
    fun `rejects malformed checksum and negative size`() {
        assertThrows(IllegalArgumentException::class.java) { spec(expectedSha256 = "abc123") }
        assertThrows(IllegalArgumentException::class.java) { spec(expectedSizeBytes = -1L) }
    }

    @Test
    fun `accepts absent checksum and unknown size`() {
        val result = spec(expectedSha256 = null, expectedSizeBytes = null, validator = null)
        assertFalse(result.hasChecksum)
        assertEquals(null, result.expectedSizeBytes)
    }
}
