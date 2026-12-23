package ua.stozhar.core.download

import org.junit.Assert.assertEquals
import org.junit.Test
import ua.stozhar.core.database.entity.DownloadEntity
import ua.stozhar.core.model.PackState

class RoomDownloadStoreMappingTest {
    @Test
    fun `record survives a round trip through the room entity`() {
        val record =
            DownloadRecord(
                packId = "map-ukraine",
                sourceId = "mapsforge-map-ukraine",
                url = "https://download.mapsforge.org/maps/v5/europe/ukraine.map",
                mirrors = listOf("https://ftp-stud.hs-esslingen.de/maps/v5/europe/ukraine.map"),
                fileName = "ukraine.map",
                versionValue = "3417f621-65c30ce9c8d16",
                validator = "\"3417f621-65c30ce9c8d16\"",
                expectedSha256 = "a".repeat(64),
                expectedSizeBytes = 873_985_569L,
                totalBytes = 873_985_569L,
                downloadedBytes = 438_000_000L,
                state = PackState.PAUSED,
                errorCode = null,
                attempts = 2,
                updatedAt = 1_798_060_391_000L,
            )

        val entity = record.toEntity()
        val restored = entity.toRecord()

        assertEquals(record, restored)
        assertEquals("https://ftp-stud.hs-esslingen.de/maps/v5/europe/ukraine.map", entity.mirrors)
    }

    @Test
    fun `entity from an older schema without total bytes falls back to expected size`() {
        val entity =
            DownloadEntity(
                packId = "poi-ukraine",
                sourceId = "mapsforge-poi-ukraine",
                url = "https://download.mapsforge.org/pois/v5/europe/ukraine.poi",
                mirrors = "",
                fileName = "ukraine.poi",
                versionValue = "etag-2",
                expectedSizeBytes = 269_451_264L,
                totalBytes = null,
                downloadedBytes = 1_024L,
                state = PackState.DOWNLOADING,
                updatedAt = 1L,
            )

        val record = entity.toRecord()

        assertEquals(emptyList<String>(), record.mirrors)
        assertEquals(269_451_264L, record.totalBytes)
        assertEquals(PackState.DOWNLOADING, record.state)
        assertEquals("etag-2", record.toSpec().versionValue)
    }

    @Test
    fun `mirror list encoding round trips and ignores blank lines`() {
        assertEquals("", encodeMirrors(emptyList()))
        assertEquals("a\nb", encodeMirrors(listOf("a", "b")))
        assertEquals(listOf("a", "b"), decodeMirrors("a\n\nb\n"))
        assertEquals(emptyList<String>(), decodeMirrors("  "))
    }
}
