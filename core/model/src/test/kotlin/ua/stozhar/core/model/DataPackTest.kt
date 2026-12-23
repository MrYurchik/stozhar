package ua.stozhar.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class DataPackTest {
    private val source =
        DataSource(
            id = "map_ukraine",
            type = SourceType.HTTP_FILE,
            url = "https://download.mapsforge.org/maps/v5/europe/ukraine.map",
            updateSignal = UpdateSignal.HTTP_LAST_MODIFIED,
        )

    private fun pack(
        state: PackState = PackState.NOT_INSTALLED,
        installedVersion: PackVersion? = null,
        availableVersion: PackVersion? = null,
        downloadedBytes: Long = 0L,
        totalBytes: Long? = null,
    ) = DataPack(
        id = "map_ukraine",
        type = PackType.MAP,
        source = source,
        state = state,
        installedVersion = installedVersion,
        availableVersion = availableVersion,
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes,
    )

    private fun installedPack(localPath: String): DataPack =
        DataPack(
            id = "map_ukraine",
            type = PackType.MAP,
            source = source,
            state = PackState.INSTALLED,
            installedVersion = PackVersion(value = "etag-1"),
            availableVersion = PackVersion(value = "etag-1"),
            localPath = localPath,
        )

    private fun failedPack(errorMessage: String?): DataPack =
        DataPack(
            id = "map_ukraine",
            type = PackType.MAP,
            source = source,
            state = PackState.FAILED,
            installedVersion = PackVersion(value = "etag-1"),
            availableVersion = PackVersion(value = "etag-2"),
            errorMessage = errorMessage,
        )

    @Test
    fun `not installed pack has no installed version and no update`() {
        val dataPack = pack(availableVersion = PackVersion(value = "etag-1"))
        assertEquals(PackState.NOT_INSTALLED, dataPack.state)
        assertFalse(dataPack.updateAvailable)
    }

    @Test
    fun `installed pack with same version is up to date`() {
        val version = PackVersion(value = "2026-12-01", publishedAt = Instant.parse("2026-12-01T00:00:00Z"))
        val dataPack =
            pack(
                state = PackState.INSTALLED,
                installedVersion = version,
                availableVersion = version.copy(sizeBytes = 2048L),
                totalBytes = 2048L,
                downloadedBytes = 2048L,
            )
        assertEquals(PackState.INSTALLED, dataPack.state)
        assertFalse(dataPack.updateAvailable)
    }

    @Test
    fun `installed pack with different available version exposes update`() {
        val dataPack =
            pack(
                state = PackState.INSTALLED,
                installedVersion = PackVersion(value = "etag-1"),
                availableVersion = PackVersion(value = "etag-2"),
            )
        assertTrue(dataPack.updateAvailable)
    }

    @Test
    fun `download over an installed version keeps old version and reports update`() {
        val dataPack =
            pack(
                state = PackState.DOWNLOADING,
                installedVersion = PackVersion(value = "etag-1"),
                availableVersion = PackVersion(value = "etag-2"),
                downloadedBytes = 512L,
                totalBytes = 1024L,
            )
        assertTrue(dataPack.updateAvailable)
        assertEquals(512L, dataPack.downloadedBytes)
    }

    @Test
    fun `failed update keeps installed version and requires error message`() {
        val failed = failedPack("checksum mismatch")
        assertTrue(failed.updateAvailable)

        assertThrows(IllegalArgumentException::class.java) {
            failedPack(" ")
        }
    }

    @Test
    fun `stores a valid local path`() {
        val dataPack = installedPack("/data/packs/ukraine.map")
        assertEquals("/data/packs/ukraine.map", dataPack.localPath)
    }

    @Test
    fun `rejects invalid invariants`() {
        assertThrows(IllegalArgumentException::class.java) {
            DataPack(id = " ", type = PackType.MAP, source = source)
        }
        assertThrows(IllegalArgumentException::class.java) {
            pack(state = PackState.INSTALLED)
        }
        assertThrows(IllegalArgumentException::class.java) {
            pack(state = PackState.NOT_INSTALLED, installedVersion = PackVersion(value = "etag-1"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            pack(downloadedBytes = -1L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            pack(downloadedBytes = 200L, totalBytes = 100L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            pack(totalBytes = -1L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            installedPack(" ")
        }
    }
}
