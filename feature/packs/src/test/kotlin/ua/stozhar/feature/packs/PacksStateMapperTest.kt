package ua.stozhar.feature.packs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.download.DownloadFailure
import ua.stozhar.core.download.DownloadRecord
import ua.stozhar.core.download.NetworkBlockReason
import ua.stozhar.core.download.PackUpdateChecker
import ua.stozhar.core.download.PackUpdateInfo
import ua.stozhar.core.download.PackUpdateStatus
import ua.stozhar.core.model.DataSource
import ua.stozhar.core.model.PackState
import ua.stozhar.core.model.PackType
import ua.stozhar.core.model.SourceType
import ua.stozhar.core.model.UpdateSignal
import ua.stozhar.core.sources.BundledEntry
import ua.stozhar.core.sources.HttpFileEntry
import ua.stozhar.core.sources.OverpassEntry
import java.time.Instant

class PacksStateMapperTest {
    @Test
    fun `merges installed pack with available update and disk size`() {
        val entry = mapEntry()
        val download =
            DownloadRecord(
                packId = "map-ukraine",
                sourceId = "mapsforge-map-ukraine",
                url = "https://example.org/ukraine.map",
                fileName = "ukraine.map",
                versionValue = "v1",
                totalBytes = 1000L,
                downloadedBytes = 1000L,
                state = PackState.INSTALLED,
            )
        val update =
            PackUpdateInfo(
                packId = "map-ukraine",
                sourceId = "mapsforge-map-ukraine",
                status = PackUpdateStatus.UPDATE_AVAILABLE,
                installedVersionValue = "v1",
                availableVersionValue = "v2",
                availablePublishedAt = Instant.parse("2026-12-23T00:00:00Z"),
                availableSizeBytes = 1200L,
            )

        val items =
            PacksStateMapper.mapItems(
                entries = listOf(entry),
                downloads = listOf(download),
                updates = listOf(update),
                sizesByPackId = mapOf("map-ukraine" to 1000L),
            )

        assertEquals(1, items.size)
        val item = items.single()
        assertEquals(PackState.INSTALLED, item.state)
        assertTrue(item.updateAvailable)
        assertTrue(item.canUpdate)
        assertTrue(item.canDelete)
        assertFalse(item.canDownload)
        assertEquals(1000L, item.diskSizeBytes)
        assertEquals(1200L, item.availableSizeBytes)
    }

    @Test
    fun `bundled entry stays installed and disables download and delete`() {
        val bundled =
            BundledEntry(
                id = "bundled-guides",
                packId = "guides",
                packType = PackType.GUIDES,
                dataSource =
                    DataSource(
                        id = "bundled-guides",
                        type = SourceType.BUNDLED,
                        updateSignal = UpdateSignal.APP_VERSION,
                        license = "MoH",
                        attribution = "MoH Ukraine",
                    ),
            )

        val item =
            PacksStateMapper
                .mapItems(
                    entries = listOf(bundled),
                    downloads = emptyList(),
                    updates = emptyList(),
                    sizesByPackId = emptyMap(),
                ).single()

        assertTrue(item.isBundled)
        assertEquals(PackState.INSTALLED, item.state)
        assertFalse(item.canDownload)
        assertFalse(item.canDelete)
        assertFalse(item.canUpdate)
        assertFalse(item.canPause)
    }

    @Test
    fun `overpass entry is flagged query-only and disables download and update`() {
        val overpass =
            OverpassEntry(
                id = "overpass-poi",
                packId = "poi-overpass",
                packType = PackType.POI,
                dataSource =
                    DataSource(
                        id = "overpass-poi",
                        type = SourceType.OVERPASS,
                        url = "https://overpass.example.org/api/interpreter",
                        updateSignal = UpdateSignal.QUERY_DATE,
                        license = "ODbL",
                        attribution = "OSM",
                    ),
                endpoints = listOf("https://overpass.example.org/api/interpreter"),
                probeQuery = "[out:json];node(0,0,0,0);out 1;",
            )
        val update =
            PackUpdateInfo(
                packId = "poi-overpass",
                sourceId = "overpass-poi",
                status = PackUpdateStatus.UPDATE_AVAILABLE,
                availableVersionValue = "2026-12-23T00:00:00Z",
            )

        val item =
            PacksStateMapper
                .mapItems(
                    entries = listOf(overpass),
                    downloads = emptyList(),
                    updates = listOf(update),
                    sizesByPackId = emptyMap(),
                ).single()

        assertTrue(item.isQueryOnly)
        assertFalse(item.canDownload)
        assertFalse(item.canUpdate)
        assertFalse(item.updateAvailable)
    }

    @Test
    fun `downloading and paused actions match lifecycle state`() {
        val entry = mapEntry()
        val downloading =
            PacksStateMapper
                .mapItems(
                    entries = listOf(entry),
                    downloads =
                        listOf(
                            DownloadRecord(
                                packId = "map-ukraine",
                                sourceId = "mapsforge-map-ukraine",
                                url = "https://example.org/ukraine.map",
                                fileName = "ukraine.map",
                                versionValue = "v1",
                                totalBytes = 100L,
                                downloadedBytes = 40L,
                                state = PackState.DOWNLOADING,
                            ),
                        ),
                    updates = emptyList(),
                    sizesByPackId = mapOf("map-ukraine" to 40L),
                ).single()

        assertTrue(downloading.canPause)
        assertTrue(downloading.canCancel)
        assertFalse(downloading.canResume)
        assertEquals(0.4f, downloading.progressFraction ?: 0f, 0.001f)

        val paused = downloading.copy(state = PackState.PAUSED)
        assertTrue(paused.canResume)
        assertTrue(paused.canCancel)
        assertFalse(paused.canPause)
    }

    @Test
    fun `error code mapping covers all downloader and http codes`() {
        assertEquals(
            PackErrorText.Resource(R.string.packs_error_wifi_required),
            PackLabels.mapErrorCode(NetworkBlockReason.WIFI_REQUIRED.code),
        )
        assertEquals(
            PackErrorText.Resource(R.string.packs_error_no_network),
            PackLabels.mapErrorCode(NetworkBlockReason.NO_NETWORK.code),
        )
        assertEquals(
            PackErrorText.Resource(R.string.packs_error_insufficient_space),
            PackLabels.mapErrorCode(DownloadFailure.CODE_INSUFFICIENT_SPACE),
        )
        assertEquals(
            PackErrorText.Resource(R.string.packs_error_integrity),
            PackLabels.mapErrorCode(DownloadFailure.CODE_INTEGRITY),
        )
        assertEquals(
            PackErrorText.Resource(R.string.packs_error_io),
            PackLabels.mapErrorCode(DownloadFailure.CODE_IO),
        )
        assertEquals(
            PackErrorText.Resource(R.string.packs_error_storage),
            PackLabels.mapErrorCode(DownloadFailure.CODE_STORAGE),
        )
        assertEquals(
            PackErrorText.Resource(R.string.packs_error_source_check),
            PackLabels.mapErrorCode(PackUpdateChecker.CODE_SOURCE_CHECK_FAILED),
        )
        assertEquals(PackErrorText.Http(404), PackLabels.mapErrorCode("http_404"))
        assertEquals(
            PackErrorText.Resource(R.string.packs_error_unknown),
            PackLabels.mapErrorCode("http_bad"),
        )
    }

    private fun mapEntry(): HttpFileEntry =
        HttpFileEntry(
            id = "mapsforge-map-ukraine",
            packId = "map-ukraine",
            packType = PackType.MAP,
            dataSource =
                DataSource(
                    id = "mapsforge-map-ukraine",
                    type = SourceType.HTTP_FILE,
                    url = "https://example.org/ukraine.map",
                    updateSignal = UpdateSignal.HTTP_ETAG,
                    license = "ODbL",
                    attribution = "OSM",
                ),
            fileName = "ukraine.map",
            expectedSizeBytes = 1000L,
        )
}
