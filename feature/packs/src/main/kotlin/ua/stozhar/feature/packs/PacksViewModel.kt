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
import ua.stozhar.core.download.DownloadRecord
import ua.stozhar.core.download.PackUpdateInfo
import ua.stozhar.core.sources.SourceCheckException
import ua.stozhar.core.sources.SourceEntry
import ua.stozhar.core.sources.SourceRegistryException
import java.io.IOException

/**
 * Coordinates pack list observation, storage accounting, update checks and
 * download lifecycle actions for [PacksScreen].
 */
@Suppress("TooManyFunctions")
class PacksViewModel(
    private val gateway: PacksGateway,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val externalScope: CoroutineScope? = null,
) : ViewModel() {
    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope
    private val _uiState = MutableStateFlow(PacksUiState())
    val uiState: StateFlow<PacksUiState> = _uiState.asStateFlow()

    private var observeJob: Job? = null
    private var entries: List<SourceEntry> = emptyList()

    init {
        load()
    }

    /** Reloads the source registry and restarts observation of downloads and updates. */
    fun retryLoad() {
        load()
    }

    /** Refreshes connectivity status and disk usage snapshot. */
    fun refreshEnvironment() {
        val offline = gateway.isOffline()
        _uiState.update { it.copy(isOffline = offline) }
        if (entries.isNotEmpty()) {
            scope.launch {
                refreshStorageSnapshot()
            }
        }
    }

    /** Persists the Wi-Fi-only download preference. */
    fun setWifiOnly(enabled: Boolean) {
        gateway.setWifiOnly(enabled)
        _uiState.update { it.copy(wifiOnly = enabled) }
    }

    /** Runs a manual metadata-only update check for all packs. */
    fun checkForUpdates() {
        if (_uiState.value.isRefreshingUpdates) return
        _uiState.update { it.copy(isRefreshingUpdates = true, message = null) }
        scope.launch {
            val message =
                try {
                    val summary = withContext(ioDispatcher) { gateway.checkForUpdates() }
                    when {
                        summary.skippedOffline -> PacksMessage.UpdatesOffline
                        summary.hasUpdates -> PacksMessage.UpdatesFound(summary.updatesAvailable.size)
                        summary.failures.isNotEmpty() -> PacksMessage.UpdatesPartialError(summary.failures.size)
                        else -> PacksMessage.UpdatesUpToDate
                    }
                } catch (expected: CancellationException) {
                    throw expected
                } catch (ignored: IOException) {
                    PacksMessage.UpdatesFailed
                } catch (ignored: SourceCheckException) {
                    PacksMessage.UpdatesFailed
                } catch (ignored: IllegalStateException) {
                    PacksMessage.UpdatesFailed
                }
            _uiState.update {
                it.copy(
                    isRefreshingUpdates = false,
                    isOffline = gateway.isOffline(),
                    message = message,
                )
            }
        }
    }

    /** Starts downloading [packId] after resolving metadata when needed. */
    fun downloadPack(packId: String) {
        scope.launch {
            val result = withContext(ioDispatcher) { gateway.downloadPack(packId) }
            applyActionResult(result)
        }
    }

    /** Pauses an in-progress download of [packId]. */
    fun pausePack(packId: String) {
        scope.launch {
            withContext(ioDispatcher) { gateway.pausePack(packId) }
            refreshStorageSnapshot()
        }
    }

    /** Resumes a paused download of [packId]. */
    fun resumePack(packId: String) {
        scope.launch {
            withContext(ioDispatcher) { gateway.resumePack(packId) }
        }
    }

    /** Retries a failed download of [packId]. */
    fun retryPack(packId: String) {
        scope.launch {
            withContext(ioDispatcher) { gateway.retryPack(packId) }
        }
    }

    /** Cancels an active or paused download of [packId] and deletes partial data. */
    fun cancelDownload(packId: String) {
        scope.launch {
            withContext(ioDispatcher) { gateway.cancelDownload(packId) }
            refreshStorageSnapshot()
        }
    }

    /** Starts downloading the available update for [packId]. */
    fun updatePack(packId: String) {
        scope.launch {
            val result = withContext(ioDispatcher) { gateway.updatePack(packId) }
            applyActionResult(result, isUpdate = true)
        }
    }

    /** Opens the delete confirmation dialog for [packId]. */
    fun requestDeletePack(packId: String) {
        val item = _uiState.value.items.firstOrNull { it.packId == packId } ?: return
        _uiState.update { it.copy(pendingDelete = item) }
    }

    /** Dismisses the delete confirmation dialog without modifying files. */
    fun dismissDeleteDialog() {
        _uiState.update { it.copy(pendingDelete = null) }
    }

    /** Confirms deletion of the pending pack and refreshes used storage. */
    fun confirmDeletePack() {
        val target = _uiState.value.pendingDelete ?: return
        _uiState.update { it.copy(pendingDelete = null) }
        scope.launch {
            val deleted = withContext(ioDispatcher) { gateway.deletePack(target.packId) }
            refreshStorageSnapshot()
            _uiState.update {
                it.copy(
                    message = if (deleted) PacksMessage.PackDeleted else PacksMessage.DeleteFailed,
                )
            }
        }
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
                wifiOnly = gateway.isWifiOnly(),
            )
        }
        observeJob =
            scope.launch {
                val loadedEntries =
                    try {
                        withContext(ioDispatcher) { gateway.loadEntries() }
                    } catch (ignored: SourceRegistryException) {
                        _uiState.update { it.copy(isLoading = false, loadFailed = true, items = emptyList()) }
                        return@launch
                    }
                entries = loadedEntries
                combine(
                    gateway.observeDownloads(),
                    gateway.observeUpdates(),
                ) { downloads: List<DownloadRecord>, updates: List<PackUpdateInfo> ->
                    downloads to updates
                }.collect { (downloads, updates) ->
                    val storage =
                        withContext(ioDispatcher) {
                            gateway.storageStats(entries.map { it.packId })
                        }
                    val mapped =
                        PacksStateMapper.mapItems(
                            entries = entries,
                            downloads = downloads,
                            updates = updates,
                            sizesByPackId = storage.bytesByPackId,
                        )
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            loadFailed = false,
                            isOffline = gateway.isOffline(),
                            wifiOnly = gateway.isWifiOnly(),
                            usedStorageBytes = storage.usedBytes,
                            freeStorageBytes = storage.freeBytes,
                            items = mapped,
                        )
                    }
                }
            }
    }

    private suspend fun refreshStorageSnapshot() {
        val storage = withContext(ioDispatcher) { gateway.storageStats(entries.map { it.packId }) }
        _uiState.update { current ->
            val updatedItems =
                current.items.map { item ->
                    item.copy(diskSizeBytes = storage.bytesByPackId[item.packId] ?: 0L)
                }
            current.copy(
                isOffline = gateway.isOffline(),
                usedStorageBytes = storage.usedBytes,
                freeStorageBytes = storage.freeBytes,
                items = updatedItems,
            )
        }
    }

    private fun applyActionResult(
        result: PackActionResult,
        isUpdate: Boolean = false,
    ) {
        val message =
            when (result) {
                PackActionResult.Started -> {
                    null
                }

                PackActionResult.Offline -> {
                    PacksMessage.DownloadOffline
                }

                PackActionResult.UpdateUnavailable -> {
                    PacksMessage.UpdateUnavailable()
                }

                is PackActionResult.Failed -> {
                    if (isUpdate) {
                        PacksMessage.UpdateUnavailable(result.errorCode)
                    } else {
                        PacksMessage.DownloadStartFailed(result.errorCode)
                    }
                }
            }
        _uiState.update {
            it.copy(
                isOffline = gateway.isOffline(),
                message = message,
            )
        }
    }

    companion object {
        /** Creates a [ViewModelProvider.Factory] backed by [AndroidPacksGateway]. */
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    PacksViewModel(AndroidPacksGateway(appContext)) as T
            }
        }
    }
}
