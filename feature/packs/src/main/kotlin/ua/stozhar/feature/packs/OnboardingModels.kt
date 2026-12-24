package ua.stozhar.feature.packs

import kotlinx.coroutines.flow.Flow
import ua.stozhar.core.download.DownloadPolicy
import ua.stozhar.core.download.DownloadRecord
import ua.stozhar.core.download.PackUpdateInfo
import ua.stozhar.core.model.DeviceProfile
import ua.stozhar.core.sources.SourceEntry

/** Summary of attempting to enqueue every pack in an onboarding preset bundle. */
data class OnboardingStartResult(
    val startedCount: Int,
    val offlineCount: Int,
    val failedCount: Int,
)

/** Transient feedback banner displayed on the onboarding wizard screen. */
sealed interface OnboardingMessage {
    data object NoStorageAvailable : OnboardingMessage

    data object Offline : OnboardingMessage

    data class StartPartialFailure(
        val startedCount: Int,
        val failedCount: Int,
        val offlineCount: Int = 0,
    ) : OnboardingMessage

    data object StartFailed : OnboardingMessage
}

/** Where a transient [OnboardingMessage] is rendered on the onboarding wizard. */
enum class OnboardingMessagePlacement {
    /** Under the header, visible while the user is at the top of the list. */
    TopBanner,

    /** Next to the footer actions, visible right after a primary CTA tap. */
    Footer,
}

/**
 * Start-button feedback ([OnboardingMessage.Offline],
 * [OnboardingMessage.StartFailed], [OnboardingMessage.StartPartialFailure])
 * is produced while the user is scrolled to the footer CTA, so it must be
 * rendered next to that CTA. [OnboardingMessage.NoStorageAvailable] comes from
 * the initial snapshot when the user is at the top, so it stays at the top.
 */
val OnboardingMessage.placement: OnboardingMessagePlacement
    get() =
        when (this) {
            OnboardingMessage.NoStorageAvailable -> OnboardingMessagePlacement.TopBanner

            OnboardingMessage.Offline,
            OnboardingMessage.StartFailed,
            is OnboardingMessage.StartPartialFailure,
            -> OnboardingMessagePlacement.Footer
        }

/** UI state rendered by [OnboardingScreen]. */
data class OnboardingUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val isOffline: Boolean = false,
    val isStartingDownloads: Boolean = false,
    val freeStorageBytes: Long = 0L,
    val totalRamBytes: Long? = null,
    val headroomBytes: Long = DownloadPolicy.DEFAULT_HEADROOM_BYTES,
    val bundles: List<OnboardingBundleUiModel> = emptyList(),
    val selectedBundleId: OnboardingBundleId? = null,
    val message: OnboardingMessage? = null,
    val completed: Boolean = false,
    val openPacksOnComplete: Boolean = false,
) {
    /** True when source registry loaded cleanly with no bundles available. */
    val isEmpty: Boolean
        get() = !isLoading && !loadFailed && bundles.isEmpty()

    /** The currently selected bundle when it is still present in [bundles]. */
    val selectedBundle: OnboardingBundleUiModel?
        get() = bundles.firstOrNull { it.id == selectedBundleId }

    /** True when at least one bundle fits in free device storage. */
    val hasFittingBundle: Boolean
        get() = bundles.any { it.fitsStorage }
}

/** Callbacks emitted by [OnboardingScreenContent]. */
data class OnboardingScreenActions(
    val onBack: () -> Unit,
    val onRetryLoad: () -> Unit,
    val onSelectBundle: (OnboardingBundleId) -> Unit,
    val onStartSelectedBundle: () -> Unit,
    val onSkip: () -> Unit,
    val onDismissMessage: () -> Unit,
)

/**
 * Abstraction over `:core:sources`, `:core:device` and `:core:download` so
 * [OnboardingViewModel] can be unit-tested on the JVM.
 */
interface OnboardingGateway {
    fun loadEntries(): List<SourceEntry>

    fun observeDownloads(): Flow<List<DownloadRecord>>

    fun observeUpdates(): Flow<List<PackUpdateInfo>>

    suspend fun readDeviceProfile(): DeviceProfile

    fun isOffline(): Boolean

    suspend fun startBundleDownload(packIds: List<String>): OnboardingStartResult

    fun isCompleted(): Boolean

    fun markCompleted()
}
