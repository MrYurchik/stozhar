package ua.stozhar.feature.packs

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.download.DownloadRecord
import ua.stozhar.core.download.PackUpdateInfo
import ua.stozhar.core.download.PackUpdateStatus
import ua.stozhar.core.download.UpdateCheckSummary
import ua.stozhar.core.model.DataSource
import ua.stozhar.core.model.PackState
import ua.stozhar.core.model.PackType
import ua.stozhar.core.model.SourceType
import ua.stozhar.core.model.UpdateSignal
import ua.stozhar.core.sources.HttpFileEntry
import ua.stozhar.core.sources.SourceEntry
import ua.stozhar.core.sources.SourceRegistryException

class PacksViewModelTest {
    @Test
    fun `loads entries storage and reacts to download updates`() {
        val gateway = FakePacksGateway(entries = listOf(mapEntry()), usedBytes = 500L)
        val viewModel = newViewModel(gateway)

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.loadFailed)
        assertEquals(1, state.items.size)
        assertEquals(500L, state.usedStorageBytes)
        assertEquals(PackState.NOT_INSTALLED, state.items.single().state)

        gateway.downloads.value =
            listOf(
                DownloadRecord(
                    packId = "map-ukraine",
                    sourceId = "mapsforge-map-ukraine",
                    url = "https://example.org/ukraine.map",
                    fileName = "ukraine.map",
                    versionValue = "v1",
                    totalBytes = 500L,
                    downloadedBytes = 250L,
                    state = PackState.DOWNLOADING,
                ),
            )

        assertEquals(
            PackState.DOWNLOADING,
            viewModel.uiState.value.items
                .single()
                .state,
        )
    }

    @Test
    fun `empty registry sets empty state`() {
        val viewModel = newViewModel(FakePacksGateway(entries = emptyList()))
        assertTrue(viewModel.uiState.value.isEmpty)
    }

    @Test
    fun `registry failure sets loadFailed and retry recovers`() {
        val gateway = FakePacksGateway(entries = listOf(mapEntry()), failLoad = true)
        val viewModel = newViewModel(gateway)

        assertTrue(viewModel.uiState.value.loadFailed)
        assertFalse(viewModel.uiState.value.isLoading)

        gateway.failLoad = false
        viewModel.retryLoad()

        assertFalse(viewModel.uiState.value.loadFailed)
        assertEquals(1, viewModel.uiState.value.items.size)
    }

    @Test
    fun `offline download surfaces offline message`() {
        val gateway = FakePacksGateway(entries = listOf(mapEntry()), offline = true)
        gateway.downloadResult = PackActionResult.Offline
        val viewModel = newViewModel(gateway)

        assertTrue(viewModel.uiState.value.isOffline)
        viewModel.downloadPack("map-ukraine")

        assertEquals(PacksMessage.DownloadOffline, viewModel.uiState.value.message)
    }

    @Test
    fun `download and update failures propagate error code`() {
        val gateway = FakePacksGateway(entries = listOf(mapEntry()))
        gateway.downloadResult = PackActionResult.Failed("no_network")
        val viewModel = newViewModel(gateway)

        viewModel.downloadPack("map-ukraine")
        assertEquals(PacksMessage.DownloadStartFailed("no_network"), viewModel.uiState.value.message)

        viewModel.updatePack("map-ukraine")
        assertEquals(PacksMessage.UpdateUnavailable("no_network"), viewModel.uiState.value.message)
    }

    @Test
    fun `delete confirmation deletes pack and refreshes storage`() {
        val gateway = FakePacksGateway(entries = listOf(mapEntry()), usedBytes = 1024L)
        val viewModel = newViewModel(gateway)

        viewModel.requestDeletePack("map-ukraine")
        assertEquals(
            "map-ukraine",
            viewModel.uiState.value.pendingDelete
                ?.packId,
        )

        gateway.usedBytes = 0L
        viewModel.confirmDeletePack()

        assertNull(viewModel.uiState.value.pendingDelete)
        assertEquals(listOf("map-ukraine"), gateway.deletedPacks)
        assertEquals(0L, viewModel.uiState.value.usedStorageBytes)
        assertEquals(PacksMessage.PackDeleted, viewModel.uiState.value.message)
    }

    @Test
    fun `wifi only toggle persists through gateway`() {
        val gateway = FakePacksGateway(entries = listOf(mapEntry()))
        val viewModel = newViewModel(gateway)

        viewModel.setWifiOnly(false)

        assertFalse(gateway.wifiOnlyEnabled)
        assertFalse(viewModel.uiState.value.wifiOnly)
    }

    @Test
    fun `checkForUpdates maps found and offline summaries`() {
        val gateway = FakePacksGateway(entries = listOf(mapEntry()))
        gateway.updateSummary =
            UpdateCheckSummary(
                checkedCount = 1,
                updatesAvailable =
                    listOf(
                        PackUpdateInfo(
                            packId = "map-ukraine",
                            sourceId = "mapsforge-map-ukraine",
                            status = PackUpdateStatus.UPDATE_AVAILABLE,
                        ),
                    ),
                failures = emptyList(),
                checkedAt = 10L,
            )
        val viewModel = newViewModel(gateway)

        viewModel.checkForUpdates()
        assertEquals(PacksMessage.UpdatesFound(1), viewModel.uiState.value.message)

        gateway.updateSummary =
            UpdateCheckSummary(
                checkedCount = 0,
                updatesAvailable = emptyList(),
                failures = emptyList(),
                checkedAt = 20L,
                skippedOffline = true,
            )
        viewModel.checkForUpdates()
        assertEquals(PacksMessage.UpdatesOffline, viewModel.uiState.value.message)
    }

    private fun newViewModel(gateway: FakePacksGateway): PacksViewModel =
        PacksViewModel(
            gateway = gateway,
            ioDispatcher = Dispatchers.Unconfined,
            externalScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )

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

private class FakePacksGateway(
    private val entries: List<SourceEntry>,
    var usedBytes: Long = 0L,
    var offline: Boolean = false,
    var failLoad: Boolean = false,
) : PacksGateway {
    val downloads = MutableStateFlow<List<DownloadRecord>>(emptyList())
    val updates = MutableStateFlow<List<PackUpdateInfo>>(emptyList())
    val deletedPacks = mutableListOf<String>()
    var wifiOnlyEnabled: Boolean = true
    var downloadResult: PackActionResult = PackActionResult.Started
    var updateSummary: UpdateCheckSummary =
        UpdateCheckSummary(
            checkedCount = 0,
            updatesAvailable = emptyList(),
            failures = emptyList(),
            checkedAt = 0L,
        )

    override fun loadEntries(): List<SourceEntry> {
        if (failLoad) throw SourceRegistryException("broken")
        return entries
    }

    override fun observeDownloads(): Flow<List<DownloadRecord>> = downloads

    override fun observeUpdates(): Flow<List<PackUpdateInfo>> = updates

    override fun isOffline(): Boolean = offline

    override fun isWifiOnly(): Boolean = wifiOnlyEnabled

    override fun setWifiOnly(enabled: Boolean) {
        wifiOnlyEnabled = enabled
    }

    override fun storageStats(packIds: Collection<String>): PacksStorageSnapshot =
        PacksStorageSnapshot(
            usedBytes = usedBytes,
            freeBytes = 4096L,
            bytesByPackId = packIds.associateWith { usedBytes },
        )

    override suspend fun checkForUpdates(): UpdateCheckSummary = updateSummary

    override suspend fun downloadPack(packId: String): PackActionResult = downloadResult

    override suspend fun pausePack(packId: String) = Unit

    override suspend fun resumePack(packId: String) = Unit

    override suspend fun retryPack(packId: String) = Unit

    override suspend fun cancelDownload(packId: String) = Unit

    override suspend fun updatePack(packId: String): PackActionResult = downloadResult

    override suspend fun deletePack(packId: String): Boolean {
        deletedPacks += packId
        return true
    }
}
