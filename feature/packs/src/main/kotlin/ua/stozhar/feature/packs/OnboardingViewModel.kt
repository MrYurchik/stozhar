package ua.stozhar.feature.packs

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.stozhar.core.download.DownloadPolicy
import ua.stozhar.core.download.DownloadRecord
import ua.stozhar.core.download.PackUpdateInfo
import ua.stozhar.core.model.DeviceProfile
import ua.stozhar.core.sources.SourceEntry
import ua.stozhar.core.sources.SourceRegistryException
import java.io.IOException

/**
 * Coordinates device storage detection, preset bundle sizing and first-run
 * bundle download initiation for [OnboardingScreen].
 */
class OnboardingViewModel(
    private val gateway: OnboardingGateway,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val externalScope: CoroutineScope? = null,
    private val headroomBytes: Long = DownloadPolicy.DEFAULT_HEADROOM_BYTES,
) : ViewModel() {
    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope
    private val _uiState = MutableStateFlow(OnboardingUiState(headroomBytes = headroomBytes))
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private var observeJob: Job? = null
    private var entries: List<SourceEntry> = emptyList()
    private var latestDeviceProfile: DeviceProfile? = null
    private var latestDownloads: List<DownloadRecord> = emptyList()
    private var latestUpdates: List<PackUpdateInfo> = emptyList()

    init {
        load()
    }

    /** Reloads device capabilities, source registry entries and bundle states. */
    fun retryLoad() {
        load()
    }

    /** Refreshes device free storage and network status when returning to the screen. */
    fun refreshEnvironment() {
        val offline = gateway.isOffline()
        _uiState.update { it.copy(isOffline = offline) }
        if (entries.isEmpty()) return
        scope.launch {
            val profile =
                try {
                    withContext(ioDispatcher) { gateway.readDeviceProfile() }
                } catch (expected: CancellationException) {
                    throw expected
                } catch (ignored: IOException) {
                    return@launch
                } catch (ignored: IllegalArgumentException) {
                    return@launch
                } catch (ignored: IllegalStateException) {
                    return@launch
                }
            latestDeviceProfile = profile
            applySnapshot(
                freeStorageBytes = profile.freeStorageBytes,
                totalRamBytes = profile.totalRamBytes,
                downloads = latestDownloads,
                updates = latestUpdates,
            )
        }
    }

    /** Selects [bundleId] only if it exists and fits in available device storage. */
    fun selectBundle(bundleId: OnboardingBundleId) {
        val target = _uiState.value.bundles.firstOrNull { it.id == bundleId } ?: return
        if (!target.fitsStorage) return
        _uiState.update { it.copy(selectedBundleId = bundleId, message = null) }
    }

    /** Starts downloading the selected bundle and marks onboarding complete on success. */
    fun startSelectedBundle() {
        val current = _uiState.value
        if (current.isStartingDownloads) return
        val bundle = current.selectedBundle
        when {
            bundle == null || !bundle.fitsStorage -> {
                _uiState.update { it.copy(message = OnboardingMessage.NoStorageAvailable) }
            }

            bundle.allInstalled -> {
                gateway.markCompleted()
                _uiState.update { it.copy(completed = true, openPacksOnComplete = false) }
            }

            gateway.isOffline() -> {
                _uiState.update { it.copy(isOffline = true, message = OnboardingMessage.Offline) }
            }

            else -> {
                enqueueBundle(bundle)
            }
        }
    }

    private fun enqueueBundle(bundle: OnboardingBundleUiModel) {
        _uiState.update { it.copy(isStartingDownloads = true, message = null) }
        scope.launch {
            val result =
                try {
                    withContext(ioDispatcher) { gateway.startBundleDownload(bundle.downloadablePackIds) }
                } catch (expected: CancellationException) {
                    throw expected
                } catch (ignored: IOException) {
                    OnboardingStartResult(
                        startedCount = 0,
                        offlineCount = 0,
                        failedCount = bundle.downloadablePackIds.size,
                    )
                } catch (ignored: IllegalStateException) {
                    OnboardingStartResult(
                        startedCount = 0,
                        offlineCount = 0,
                        failedCount = bundle.downloadablePackIds.size,
                    )
                }
            applyStartResult(result)
        }
    }

    private fun applyStartResult(result: OnboardingStartResult) {
        val offline = gateway.isOffline()
        when {
            result.startedCount > 0 && result.failedCount == 0 && result.offlineCount == 0 -> {
                gateway.markCompleted()
                _uiState.update {
                    it.copy(
                        isStartingDownloads = false,
                        isOffline = offline,
                        completed = true,
                        openPacksOnComplete = true,
                    )
                }
            }

            result.startedCount > 0 -> {
                _uiState.update {
                    it.copy(
                        isStartingDownloads = false,
                        isOffline = offline || result.offlineCount > 0,
                        message =
                            OnboardingMessage.StartPartialFailure(
                                startedCount = result.startedCount,
                                failedCount = result.failedCount,
                                offlineCount = result.offlineCount,
                            ),
                        openPacksOnComplete = false,
                    )
                }
            }

            result.offlineCount > 0 -> {
                _uiState.update {
                    it.copy(
                        isStartingDownloads = false,
                        isOffline = true,
                        message = OnboardingMessage.Offline,
                    )
                }
            }

            else -> {
                _uiState.update {
                    it.copy(
                        isStartingDownloads = false,
                        isOffline = offline,
                        message = OnboardingMessage.StartFailed,
                    )
                }
            }
        }
    }

    /** Marks onboarding complete without starting any downloads. */
    fun skipOnboarding() {
        gateway.markCompleted()
        _uiState.update { it.copy(completed = true, openPacksOnComplete = false) }
    }

    /** Clears the current feedback message banner. */
    fun dismissMessage() {
        _uiState.update { it.copy(message = null) }
    }

    private fun load() {
        observeJob?.cancel()
        _uiState.update {
            it.copy(
                isLoading = true,
                loadFailed = false,
                isOffline = gateway.isOffline(),
                message = null,
            )
        }
        observeJob =
            scope.launch {
                val loadedEntries =
                    try {
                        withContext(ioDispatcher) { gateway.loadEntries() }
                    } catch (ignored: SourceRegistryException) {
                        _uiState.update { it.copy(isLoading = false, loadFailed = true, bundles = emptyList()) }
                        return@launch
                    }
                val profile =
                    try {
                        withContext(ioDispatcher) { gateway.readDeviceProfile() }
                    } catch (expected: CancellationException) {
                        throw expected
                    } catch (ignored: IOException) {
                        _uiState.update { it.copy(isLoading = false, loadFailed = true, bundles = emptyList()) }
                        return@launch
                    } catch (ignored: IllegalArgumentException) {
                        _uiState.update { it.copy(isLoading = false, loadFailed = true, bundles = emptyList()) }
                        return@launch
                    } catch (ignored: IllegalStateException) {
                        _uiState.update { it.copy(isLoading = false, loadFailed = true, bundles = emptyList()) }
                        return@launch
                    }
                entries = loadedEntries
                latestDeviceProfile = profile
                combine(
                    gateway.observeDownloads(),
                    gateway.observeUpdates(),
                ) { downloads: List<DownloadRecord>, updates: List<PackUpdateInfo> ->
                    downloads to updates
                }.collect { (downloads, updates) ->
                    latestDownloads = downloads
                    latestUpdates = updates
                    val currentProfile = latestDeviceProfile ?: profile
                    applySnapshot(
                        freeStorageBytes = currentProfile.freeStorageBytes,
                        totalRamBytes = currentProfile.totalRamBytes,
                        downloads = downloads,
                        updates = updates,
                    )
                }
            }
    }

    private fun applySnapshot(
        freeStorageBytes: Long,
        totalRamBytes: Long,
        downloads: List<DownloadRecord>,
        updates: List<PackUpdateInfo>,
    ) {
        val bundles =
            OnboardingBundleCalculator.buildBundles(
                entries = entries,
                downloads = downloads,
                updates = updates,
                freeStorageBytes = freeStorageBytes,
                headroomBytes = headroomBytes,
            )
        _uiState.update { current ->
            val keptSelection =
                current.selectedBundleId?.takeIf { id ->
                    bundles.any { it.id == id && it.fitsStorage }
                }
            val selected = keptSelection ?: OnboardingBundleCalculator.recommendedSelection(bundles)
            val nextMessage =
                when {
                    bundles.isNotEmpty() && bundles.none { it.fitsStorage } -> {
                        OnboardingMessage.NoStorageAvailable
                    }

                    current.message == OnboardingMessage.NoStorageAvailable -> {
                        null
                    }

                    else -> {
                        current.message
                    }
                }
            current.copy(
                isLoading = false,
                loadFailed = false,
                isOffline = gateway.isOffline(),
                freeStorageBytes = freeStorageBytes,
                totalRamBytes = totalRamBytes,
                bundles = bundles,
                selectedBundleId = selected,
                message = nextMessage,
            )
        }
    }

    companion object {
        /** Creates a [ViewModelProvider.Factory] backed by [AndroidOnboardingGateway]. */
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    OnboardingViewModel(AndroidOnboardingGateway(appContext)) as T
            }
        }
    }
}
