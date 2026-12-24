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
import ua.stozhar.core.model.Abi
import ua.stozhar.core.model.DataSource
import ua.stozhar.core.model.DeviceProfile
import ua.stozhar.core.model.PackState
import ua.stozhar.core.model.PackType
import ua.stozhar.core.model.SourceType
import ua.stozhar.core.model.UpdateSignal
import ua.stozhar.core.sources.HttpFileEntry
import ua.stozhar.core.sources.SourceEntry
import ua.stozhar.core.sources.SourceRegistryException

class OnboardingViewModelTest {
    @Test
    fun `selects recommended bundle when storage suffices`() {
        val gateway = FakeOnboardingGateway(freeStorageBytes = 10L * 1024 * 1024 * 1024)
        val viewModel = newViewModel(gateway)

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.loadFailed)
        assertEquals(OnboardingBundleId.RECOMMENDED, state.selectedBundleId)
        assertTrue(state.bundles.all { it.fitsStorage })
    }

    @Test
    fun `ignores selection of bundle exceeding free storage`() {
        val gateway = FakeOnboardingGateway(freeStorageBytes = 1_500_000_000L)
        val viewModel = newViewModel(gateway)

        assertEquals(OnboardingBundleId.MINIMAL, viewModel.uiState.value.selectedBundleId)
        viewModel.selectBundle(OnboardingBundleId.FULL)
        assertEquals(OnboardingBundleId.MINIMAL, viewModel.uiState.value.selectedBundleId)
    }

    @Test
    fun `clears selection and shows message when no bundle fits`() {
        val gateway = FakeOnboardingGateway(freeStorageBytes = 100_000_000L)
        val viewModel = newViewModel(gateway)

        val state = viewModel.uiState.value
        assertNull(state.selectedBundleId)
        assertEquals(OnboardingMessage.NoStorageAvailable, state.message)

        // Increasing storage and refreshing clears the no-storage message and selects a bundle.
        gateway.freeStorageBytes = 10L * 1024 * 1024 * 1024
        viewModel.refreshEnvironment()
        assertEquals(OnboardingBundleId.RECOMMENDED, viewModel.uiState.value.selectedBundleId)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `offline start shows offline banner without completing`() {
        val gateway = FakeOnboardingGateway(freeStorageBytes = 10L * 1024 * 1024 * 1024, offline = true)
        val viewModel = newViewModel(gateway)

        viewModel.startSelectedBundle()

        assertFalse(gateway.completed)
        assertFalse(viewModel.uiState.value.completed)
        assertEquals(OnboardingMessage.Offline, viewModel.uiState.value.message)
    }

    @Test
    fun `skip completes onboarding even when offline`() {
        val gateway = FakeOnboardingGateway(freeStorageBytes = 100_000L, offline = true)
        val viewModel = newViewModel(gateway)

        viewModel.skipOnboarding()

        assertTrue(gateway.completed)
        assertTrue(viewModel.uiState.value.completed)
        assertFalse(viewModel.uiState.value.openPacksOnComplete)
    }

    @Test
    fun `successful bundle start marks completed and opens packs`() {
        val gateway = FakeOnboardingGateway(freeStorageBytes = 10L * 1024 * 1024 * 1024)
        val viewModel = newViewModel(gateway)

        viewModel.startSelectedBundle()

        assertTrue(gateway.completed)
        assertTrue(viewModel.uiState.value.completed)
        assertTrue(viewModel.uiState.value.openPacksOnComplete)
        assertTrue(gateway.startedPackIds.contains("map-ukraine"))
    }

    @Test
    fun `refreshed device profile survives subsequent flow emissions`() {
        val gateway = FakeOnboardingGateway(freeStorageBytes = 100_000_000L, totalRamBytes = 4L * 1024 * 1024 * 1024)
        val viewModel = newViewModel(gateway)

        assertNull(viewModel.uiState.value.selectedBundleId)

        val updatedFree = 10L * 1024 * 1024 * 1024
        val updatedRam = 8L * 1024 * 1024 * 1024
        gateway.freeStorageBytes = updatedFree
        gateway.totalRamBytes = updatedRam
        viewModel.refreshEnvironment()

        assertEquals(updatedFree, viewModel.uiState.value.freeStorageBytes)
        assertEquals(updatedRam, viewModel.uiState.value.totalRamBytes)
        assertEquals(OnboardingBundleId.RECOMMENDED, viewModel.uiState.value.selectedBundleId)

        // Emit a new downloads snapshot and confirm refreshed profile is retained.
        gateway.downloads.value =
            listOf(
                DownloadRecord(
                    packId = "settlements-ukraine",
                    sourceId = "src-settlements-ukraine",
                    url = "https://example.org/settlements-ukraine",
                    fileName = "settlements-ukraine.bin",
                    versionValue = "v1",
                    totalBytes = 2_397_717L,
                    downloadedBytes = 1_000_000L,
                    state = PackState.DOWNLOADING,
                ),
            )

        assertEquals(updatedFree, viewModel.uiState.value.freeStorageBytes)
        assertEquals(updatedRam, viewModel.uiState.value.totalRamBytes)
        assertEquals(OnboardingBundleId.RECOMMENDED, viewModel.uiState.value.selectedBundleId)
    }

    @Test
    fun `partial start failure stays on screen without completing onboarding`() {
        val gateway =
            FakeOnboardingGateway(
                freeStorageBytes = 10L * 1024 * 1024 * 1024,
                startResult = OnboardingStartResult(startedCount = 2, offlineCount = 0, failedCount = 1),
            )
        val viewModel = newViewModel(gateway)

        viewModel.startSelectedBundle()

        assertFalse(gateway.completed)
        assertFalse(viewModel.uiState.value.completed)
        assertFalse(viewModel.uiState.value.openPacksOnComplete)
        assertEquals(
            OnboardingMessage.StartPartialFailure(startedCount = 2, failedCount = 1, offlineCount = 0),
            viewModel.uiState.value.message,
        )
    }

    @Test
    fun `mid-loop offline start reports skipped offline packs without completing`() {
        val gateway =
            FakeOnboardingGateway(
                freeStorageBytes = 10L * 1024 * 1024 * 1024,
                startResult = OnboardingStartResult(startedCount = 1, offlineCount = 2, failedCount = 0),
            )
        val viewModel = newViewModel(gateway)

        viewModel.startSelectedBundle()

        assertFalse(gateway.completed)
        assertFalse(viewModel.uiState.value.completed)
        assertFalse(viewModel.uiState.value.openPacksOnComplete)
        assertTrue(viewModel.uiState.value.isOffline)
        assertEquals(
            OnboardingMessage.StartPartialFailure(startedCount = 1, failedCount = 0, offlineCount = 2),
            viewModel.uiState.value.message,
        )
    }

    @Test
    fun `illegal state during start reports start failed`() {
        val gateway =
            FakeOnboardingGateway(
                freeStorageBytes = 10L * 1024 * 1024 * 1024,
                throwOnStart = IllegalStateException("workmanager unavailable"),
            )
        val viewModel = newViewModel(gateway)

        viewModel.startSelectedBundle()

        assertFalse(gateway.completed)
        assertFalse(viewModel.uiState.value.completed)
        assertFalse(viewModel.uiState.value.isStartingDownloads)
        assertEquals(OnboardingMessage.StartFailed, viewModel.uiState.value.message)
    }

    @Test
    fun `registry load failure recovers on retry`() {
        val gateway = FakeOnboardingGateway(freeStorageBytes = 10L * 1024 * 1024 * 1024, failLoad = true)
        val viewModel = newViewModel(gateway)

        assertTrue(viewModel.uiState.value.loadFailed)

        gateway.failLoad = false
        viewModel.retryLoad()

        assertFalse(viewModel.uiState.value.loadFailed)
        assertEquals(3, viewModel.uiState.value.bundles.size)
    }

    private fun newViewModel(gateway: FakeOnboardingGateway): OnboardingViewModel =
        OnboardingViewModel(
            gateway = gateway,
            ioDispatcher = Dispatchers.Unconfined,
            externalScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            headroomBytes = 32L * 1024 * 1024,
        )

    private class FakeOnboardingGateway(
        var freeStorageBytes: Long,
        var totalRamBytes: Long = 6L * 1024 * 1024 * 1024,
        var offline: Boolean = false,
        var failLoad: Boolean = false,
        var startResult: OnboardingStartResult? = null,
        var throwOnStart: Throwable? = null,
    ) : OnboardingGateway {
        val downloads = MutableStateFlow<List<DownloadRecord>>(emptyList())
        val updates = MutableStateFlow<List<PackUpdateInfo>>(emptyList())
        var completed: Boolean = false
        var startedPackIds: List<String> = emptyList()

        override fun loadEntries(): List<SourceEntry> {
            if (failLoad) throw SourceRegistryException("broken")
            return listOf(
                httpEntry("map-ukraine", PackType.MAP, 873_985_569L),
                httpEntry("settlements-ukraine", PackType.SETTLEMENTS, 2_397_717L),
                httpEntry("poi-ukraine", PackType.POI, 269_451_264L),
                httpEntry("ai-model-qwen3-1-7b-q8", PackType.AI_MODEL, 1_834_426_016L),
                httpEntry("ai-model-qwen3-4b-q4-k-m", PackType.AI_MODEL, 2_497_280_256L),
            )
        }

        override fun observeDownloads(): Flow<List<DownloadRecord>> = downloads

        override fun observeUpdates(): Flow<List<PackUpdateInfo>> = updates

        override suspend fun readDeviceProfile(): DeviceProfile =
            DeviceProfile(
                totalRamBytes = totalRamBytes,
                availableRamBytes = 3L * 1024 * 1024 * 1024,
                abi = Abi.ARM64_V8A,
                freeStorageBytes = freeStorageBytes,
                androidSdkInt = 35,
                cpuFeatures = setOf("asimd"),
                totalStorageBytes = 64L * 1024 * 1024 * 1024,
                androidRelease = "15",
            )

        override fun isOffline(): Boolean = offline

        override suspend fun startBundleDownload(packIds: List<String>): OnboardingStartResult {
            throwOnStart?.let { throw it }
            val result =
                startResult
                    ?: if (offline) {
                        OnboardingStartResult(startedCount = 0, offlineCount = packIds.size, failedCount = 0)
                    } else {
                        startedPackIds = packIds
                        OnboardingStartResult(startedCount = packIds.size, offlineCount = 0, failedCount = 0)
                    }
            return result
        }

        override fun isCompleted(): Boolean = completed

        override fun markCompleted() {
            completed = true
        }

        private fun httpEntry(
            packId: String,
            packType: PackType,
            sizeBytes: Long,
        ): HttpFileEntry =
            HttpFileEntry(
                id = "src-$packId",
                packId = packId,
                packType = packType,
                dataSource =
                    DataSource(
                        id = "src-$packId",
                        type = SourceType.HTTP_FILE,
                        updateSignal = UpdateSignal.HTTP_ETAG,
                        url = "https://example.org/$packId",
                        license = "ODbL",
                        attribution = "OSM",
                    ),
                fileName = "$packId.bin",
                expectedSizeBytes = sizeBytes,
            )
    }
}
