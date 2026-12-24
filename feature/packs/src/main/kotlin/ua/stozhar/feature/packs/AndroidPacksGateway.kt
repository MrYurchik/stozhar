package ua.stozhar.feature.packs

import android.content.Context
import kotlinx.coroutines.flow.Flow
import ua.stozhar.core.download.AndroidNetworkMonitor
import ua.stozhar.core.download.DownloadCoordinator
import ua.stozhar.core.download.DownloadRecord
import ua.stozhar.core.download.DownloadRuntime
import ua.stozhar.core.download.NetworkStatus
import ua.stozhar.core.download.PackUpdateInfo
import ua.stozhar.core.download.PackUpdateStatus
import ua.stozhar.core.download.UpdateCheckSummary
import ua.stozhar.core.sources.SourceEntry
import ua.stozhar.core.sources.SourceRegistry

/**
 * Production [PacksGateway] wired to `:core:sources` and `:core:download`.
 */
@Suppress("TooManyFunctions")
class AndroidPacksGateway(
    context: Context,
) : PacksGateway {
    private val appContext = context.applicationContext
    private val runtime = DownloadRuntime.from(appContext)
    private val coordinator = DownloadCoordinator(appContext, runtime)
    private val networkMonitor = AndroidNetworkMonitor(appContext)

    override fun loadEntries(): List<SourceEntry> = SourceRegistry.load(appContext.assets).entries

    override fun observeDownloads(): Flow<List<DownloadRecord>> = coordinator.observeAll()

    override fun observeUpdates(): Flow<List<PackUpdateInfo>> = runtime.updateChecker.observeAll()

    override fun isOffline(): Boolean = networkMonitor.current() == NetworkStatus.NONE

    override fun isWifiOnly(): Boolean = coordinator.wifiOnly

    override fun setWifiOnly(enabled: Boolean) {
        coordinator.setWifiOnly(enabled)
    }

    override fun storageStats(packIds: Collection<String>): PacksStorageSnapshot {
        val rootDir = runtime.storage.rootDir
        val byPack = PackStorageCalculator.sizesByPackId(rootDir, packIds)
        return PacksStorageSnapshot(
            usedBytes = PackStorageCalculator.totalUsedBytes(byPack),
            freeBytes = PackStorageCalculator.freeSpaceBytes(rootDir),
            bytesByPackId = byPack,
        )
    }

    override suspend fun checkForUpdates(): UpdateCheckSummary =
        runtime.updateChecker.checkAll(includeUninstalled = true, wifiOnly = false)

    override suspend fun downloadPack(packId: String): PackActionResult =
        if (isOffline()) {
            PackActionResult.Offline
        } else {
            val resolved =
                PackUpdateResolver.resolveForDownload(
                    cached = runtime.updateStore.find(packId),
                    fetchRemote = { runtime.updateChecker.checkPack(packId) },
                )
            val spec = resolved?.toDownloadSpec()
            when {
                spec != null -> {
                    coordinator.enqueue(spec)
                    PackActionResult.Started
                }

                resolved?.errorCode != null -> {
                    PackActionResult.Failed(resolved.errorCode)
                }

                else -> {
                    PackActionResult.Failed()
                }
            }
        }

    override suspend fun pausePack(packId: String) {
        coordinator.pause(packId)
    }

    override suspend fun resumePack(packId: String) {
        coordinator.resume(packId)
    }

    override suspend fun retryPack(packId: String) {
        coordinator.retry(packId)
    }

    override suspend fun cancelDownload(packId: String) {
        coordinator.cancel(packId)
    }

    override suspend fun updatePack(packId: String): PackActionResult =
        if (isOffline()) {
            PackActionResult.Offline
        } else {
            val refreshed =
                PackUpdateResolver.resolveForUpdate(
                    cached = runtime.updateStore.find(packId),
                    fetchRemote = { runtime.updateChecker.checkPack(packId) },
                )
            val spec = refreshed?.toDownloadSpec()
            when {
                spec != null -> {
                    coordinator.enqueue(spec)
                    PackActionResult.Started
                }

                refreshed?.errorCode != null -> {
                    PackActionResult.Failed(refreshed.errorCode)
                }

                else -> {
                    PackActionResult.UpdateUnavailable
                }
            }
        }

    override suspend fun deletePack(packId: String): Boolean {
        coordinator.cancel(packId)
        val packDir = runtime.storage.packDir(packId)
        val deleted = !packDir.exists() || packDir.deleteRecursively()
        if (deleted) {
            runtime.updateStore.delete(packId)
        }
        return deleted
    }
}

/**
 * Chooses whether a cached [PackUpdateInfo] snapshot can be reused before
 * starting a download or update, or whether a fresh remote check is needed.
 */
internal object PackUpdateResolver {
    /**
     * Reuses [cached] only when it is not a failed snapshot and produces a
     * complete [ua.stozhar.core.download.DownloadSpec]; otherwise calls [fetchRemote].
     */
    suspend fun resolveForDownload(
        cached: PackUpdateInfo?,
        fetchRemote: suspend () -> PackUpdateInfo?,
    ): PackUpdateInfo? {
        val reusable =
            cached?.takeIf {
                it.status != PackUpdateStatus.FAILED && it.toDownloadSpec() != null
            }
        return reusable ?: fetchRemote()
    }

    /**
     * Reuses [cached] only when it reports an available update with a complete
     * [ua.stozhar.core.download.DownloadSpec]; otherwise calls [fetchRemote] and
     * keeps the result only if an update is available.
     */
    suspend fun resolveForUpdate(
        cached: PackUpdateInfo?,
        fetchRemote: suspend () -> PackUpdateInfo?,
    ): PackUpdateInfo? {
        val reusable =
            cached?.takeIf {
                it.updateAvailable && it.toDownloadSpec() != null
            }
        return reusable ?: fetchRemote()?.takeIf { it.updateAvailable }
    }
}
