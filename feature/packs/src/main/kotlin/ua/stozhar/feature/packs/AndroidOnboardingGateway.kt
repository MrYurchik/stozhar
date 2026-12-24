package ua.stozhar.feature.packs

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.Flow
import ua.stozhar.core.device.AndroidDeviceProbe
import ua.stozhar.core.device.DeviceCapabilityProfiler
import ua.stozhar.core.download.AndroidNetworkMonitor
import ua.stozhar.core.download.DownloadCoordinator
import ua.stozhar.core.download.DownloadRecord
import ua.stozhar.core.download.DownloadRuntime
import ua.stozhar.core.download.NetworkStatus
import ua.stozhar.core.download.PackUpdateInfo
import ua.stozhar.core.model.DeviceProfile
import ua.stozhar.core.sources.SourceEntry
import ua.stozhar.core.sources.SourceRegistry

/** Persistence helper for the first-run onboarding completion flag. */
object OnboardingPrefs {
    private const val PREFS_NAME = "stozhar_onboarding"
    private const val KEY_COMPLETED = "onboarding_completed"

    fun isCompleted(context: Context): Boolean =
        context
            .applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_COMPLETED, false)

    fun markCompleted(context: Context) {
        context
            .applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putBoolean(KEY_COMPLETED, true)
            }
    }
}

/** Production [OnboardingGateway] wired to `:core:sources`, `:core:device` and `:core:download`. */
class AndroidOnboardingGateway(
    context: Context,
) : OnboardingGateway {
    private val appContext = context.applicationContext
    private val runtime = DownloadRuntime.from(appContext)
    private val coordinator = DownloadCoordinator(appContext, runtime)
    private val networkMonitor = AndroidNetworkMonitor(appContext)
    private val deviceProfiler = DeviceCapabilityProfiler(AndroidDeviceProbe(appContext))

    override fun loadEntries(): List<SourceEntry> = SourceRegistry.load(appContext.assets).entries

    override fun observeDownloads(): Flow<List<DownloadRecord>> = coordinator.observeAll()

    override fun observeUpdates(): Flow<List<PackUpdateInfo>> = runtime.updateChecker.observeAll()

    override suspend fun readDeviceProfile(): DeviceProfile = deviceProfiler.profile()

    override fun isOffline(): Boolean = networkMonitor.current() == NetworkStatus.NONE

    override suspend fun startBundleDownload(packIds: List<String>): OnboardingStartResult {
        if (isOffline()) {
            return OnboardingStartResult(startedCount = 0, offlineCount = packIds.size, failedCount = 0)
        }
        var startedCount = 0
        var offlineCount = 0
        var failedCount = 0
        for (packId in packIds) {
            if (isOffline()) {
                offlineCount += 1
                continue
            }
            val resolved =
                PackUpdateResolver.resolveForDownload(
                    cached = runtime.updateStore.find(packId),
                    fetchRemote = { runtime.updateChecker.checkPack(packId) },
                )
            val spec = resolved?.toDownloadSpec()
            if (spec != null) {
                coordinator.enqueue(spec)
                startedCount += 1
            } else {
                failedCount += 1
            }
        }
        return OnboardingStartResult(
            startedCount = startedCount,
            offlineCount = offlineCount,
            failedCount = failedCount,
        )
    }

    override fun isCompleted(): Boolean = OnboardingPrefs.isCompleted(appContext)

    override fun markCompleted() {
        OnboardingPrefs.markCompleted(appContext)
    }
}
