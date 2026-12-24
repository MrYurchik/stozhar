package ua.stozhar.feature.packs

import kotlinx.coroutines.flow.Flow
import ua.stozhar.core.download.DownloadRecord
import ua.stozhar.core.download.PackUpdateInfo
import ua.stozhar.core.download.PackUpdateStatus
import ua.stozhar.core.download.UpdateCheckSummary
import ua.stozhar.core.model.PackState
import ua.stozhar.core.model.PackType
import ua.stozhar.core.sources.BundledEntry
import ua.stozhar.core.sources.OverpassEntry
import ua.stozhar.core.sources.SourceEntry
import java.time.Instant

/** Snapshot of on-disk storage used by downloaded packs and free volume space. */
data class PacksStorageSnapshot(
    val usedBytes: Long,
    val freeBytes: Long,
    val bytesByPackId: Map<String, Long>,
)

/** UI representation of one data pack entry on the packs management screen. */
data class PackItemUiModel(
    val packId: String,
    val sourceId: String,
    val packType: PackType,
    val fileName: String?,
    val isBundled: Boolean,
    val isQueryOnly: Boolean = false,
    val state: PackState,
    val downloadedBytes: Long,
    val totalBytes: Long?,
    val expectedSizeBytes: Long?,
    val diskSizeBytes: Long,
    val updateAvailable: Boolean,
    val availablePublishedAt: Instant?,
    val availableSizeBytes: Long?,
    val errorCode: String?,
    val progressFraction: Float?,
) {
    /** True when the pack can be deleted by the user from device storage. */
    val canDelete: Boolean
        get() = !isBundled && (state == PackState.INSTALLED || diskSizeBytes > 0L)

    /** True when an in-progress transfer can be paused. */
    val canPause: Boolean
        get() = !isBundled && (state == PackState.QUEUED || state == PackState.DOWNLOADING)

    /** True when a paused transfer can be resumed. */
    val canResume: Boolean
        get() = !isBundled && state == PackState.PAUSED

    /** True when a failed transfer can be retried. */
    val canRetry: Boolean
        get() = !isBundled && state == PackState.FAILED

    /** True when an incomplete transfer can be cancelled. */
    val canCancel: Boolean
        get() =
            !isBundled &&
                (
                    state == PackState.QUEUED ||
                        state == PackState.DOWNLOADING ||
                        state == PackState.PAUSED ||
                        state == PackState.VERIFYING ||
                        state == PackState.FAILED
                )

    /** True when the pack can be downloaded by the user. */
    val canDownload: Boolean
        get() = !isBundled && !isQueryOnly && state == PackState.NOT_INSTALLED

    /** True when a newer version is available for an installed pack. */
    val canUpdate: Boolean
        get() = !isBundled && !isQueryOnly && state == PackState.INSTALLED && updateAvailable

    /** True when the card should render an active or paused progress indicator. */
    val showProgress: Boolean
        get() =
            state == PackState.QUEUED ||
                state == PackState.DOWNLOADING ||
                state == PackState.PAUSED ||
                state == PackState.VERIFYING
}

/** Callbacks emitted by [PacksScreenContent]. */
data class PacksScreenActions(
    val onBack: () -> Unit,
    val onRetryLoad: () -> Unit,
    val onCheckUpdates: () -> Unit,
    val onWifiOnlyChange: (Boolean) -> Unit,
    val onDownload: (String) -> Unit,
    val onPause: (String) -> Unit,
    val onResume: (String) -> Unit,
    val onRetry: (String) -> Unit,
    val onCancel: (String) -> Unit,
    val onUpdate: (String) -> Unit,
    val onRequestDelete: (String) -> Unit,
    val onDismissDelete: () -> Unit,
    val onConfirmDelete: () -> Unit,
    val onDismissMessage: () -> Unit,
    val onOpenOnboarding: (() -> Unit)? = null,
)

/** Transient feedback message shown in a banner on the packs screen. */
sealed interface PacksMessage {
    data object UpdatesUpToDate : PacksMessage

    data class UpdatesFound(
        val count: Int,
    ) : PacksMessage

    data object UpdatesOffline : PacksMessage

    data class UpdatesPartialError(
        val failureCount: Int,
    ) : PacksMessage

    data object UpdatesFailed : PacksMessage

    data object DownloadOffline : PacksMessage

    data class DownloadStartFailed(
        val errorCode: String? = null,
    ) : PacksMessage

    data class UpdateUnavailable(
        val errorCode: String? = null,
    ) : PacksMessage

    data object DeleteFailed : PacksMessage

    data object PackDeleted : PacksMessage
}

/** State rendered by [PacksScreen]. */
data class PacksUiState(
    val isLoading: Boolean = true,
    val isRefreshingUpdates: Boolean = false,
    val loadFailed: Boolean = false,
    val isOffline: Boolean = false,
    val wifiOnly: Boolean = true,
    val usedStorageBytes: Long = 0L,
    val freeStorageBytes: Long = 0L,
    val items: List<PackItemUiModel> = emptyList(),
    val pendingDelete: PackItemUiModel? = null,
    val message: PacksMessage? = null,
) {
    /** True when the list finished loading without error and contains no packs. */
    val isEmpty: Boolean
        get() = !isLoading && !loadFailed && items.isEmpty()
}

/** Outcome of starting a download or update from the packs screen. */
sealed interface PackActionResult {
    data object Started : PackActionResult

    data object Offline : PackActionResult

    data object UpdateUnavailable : PackActionResult

    data class Failed(
        val errorCode: String? = null,
    ) : PackActionResult
}

/**
 * Abstraction over `:core:sources` and `:core:download` so [PacksViewModel]
 * can be unit-tested on the JVM without Android, Room or WorkManager.
 */
@Suppress("TooManyFunctions")
interface PacksGateway {
    fun loadEntries(): List<SourceEntry>

    fun observeDownloads(): Flow<List<DownloadRecord>>

    fun observeUpdates(): Flow<List<PackUpdateInfo>>

    fun isOffline(): Boolean

    fun isWifiOnly(): Boolean

    fun setWifiOnly(enabled: Boolean)

    fun storageStats(packIds: Collection<String>): PacksStorageSnapshot

    suspend fun checkForUpdates(): UpdateCheckSummary

    suspend fun downloadPack(packId: String): PackActionResult

    suspend fun pausePack(packId: String)

    suspend fun resumePack(packId: String)

    suspend fun retryPack(packId: String)

    suspend fun cancelDownload(packId: String)

    suspend fun updatePack(packId: String): PackActionResult

    suspend fun deletePack(packId: String): Boolean
}

/** Pure mapper merging registry entries, download state, update snapshots and disk sizes. */
object PacksStateMapper {
    fun mapItems(
        entries: List<SourceEntry>,
        downloads: List<DownloadRecord>,
        updates: List<PackUpdateInfo>,
        sizesByPackId: Map<String, Long>,
    ): List<PackItemUiModel> {
        val downloadsByPack = downloads.associateBy { it.packId }
        val updatesByPack = updates.associateBy { it.packId }
        return entries.map { entry ->
            val download = downloadsByPack[entry.packId]
            val update = updatesByPack[entry.packId]
            val isBundled = entry is BundledEntry
            val isQueryOnly = entry is OverpassEntry
            val state =
                when {
                    isBundled -> PackState.INSTALLED
                    download != null -> download.state
                    else -> PackState.NOT_INSTALLED
                }
            PackItemUiModel(
                packId = entry.packId,
                sourceId = entry.id,
                packType = entry.packType,
                fileName = download?.fileName ?: update?.resolvedFileName ?: entry.fileName,
                isBundled = isBundled,
                isQueryOnly = isQueryOnly,
                state = state,
                downloadedBytes = download?.downloadedBytes ?: 0L,
                totalBytes = download?.totalBytes,
                expectedSizeBytes = entry.expectedSizeBytes,
                diskSizeBytes = sizesByPackId[entry.packId] ?: 0L,
                updateAvailable = !isBundled && !isQueryOnly && update?.status == PackUpdateStatus.UPDATE_AVAILABLE,
                availablePublishedAt = update?.availablePublishedAt,
                availableSizeBytes = update?.availableSizeBytes,
                errorCode = download?.errorCode ?: update?.errorCode,
                progressFraction = download?.progressFraction,
            )
        }
    }
}
