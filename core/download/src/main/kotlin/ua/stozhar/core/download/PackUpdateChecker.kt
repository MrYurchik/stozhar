package ua.stozhar.core.download

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import ua.stozhar.core.model.PackState
import ua.stozhar.core.model.PackVersion
import ua.stozhar.core.sources.BundledEntry
import ua.stozhar.core.sources.SourceAdapters
import ua.stozhar.core.sources.SourceCheckException
import ua.stozhar.core.sources.SourceEntry
import ua.stozhar.core.sources.SourceRegistry
import java.io.IOException

/**
 * Checks registered data packs for upstream updates without downloading them.
 *
 * Each check delegates to `:core:sources` ([SourceAdapters.check]), which uses
 * lightweight metadata requests (`HEAD` / conditional `If-None-Match` or
 * `If-Modified-Since`, Kiwix OPDS feed, Hugging Face API, Overpass probe).
 * The checker compares the returned [PackVersion] against the installed
 * version stored in [downloadStore] and persists the result in [updateStore].
 *
 * Large pack files are never downloaded automatically: the checker only records
 * metadata (version token, publication date and size) so the UI can show
 * `R.string.update_status_available` and let the user decide when to update.
 * When a transient error occurs for a pack that already has a discovered update
 * different from the installed version, status remains
 * [PackUpdateStatus.UPDATE_AVAILABLE] and [PackUpdateInfo.errorCode] records
 * the failure so the UI keeps surfacing the available update.
 */
class PackUpdateChecker(
    private val registry: SourceRegistry,
    private val adapters: SourceAdapters,
    private val downloadStore: DownloadStore,
    private val updateStore: UpdateCheckStore,
    private val networkMonitor: NetworkMonitor,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    /** Observes the latest update snapshot for [packId]. */
    fun observe(packId: String): Flow<PackUpdateInfo?> = updateStore.observe(packId)

    /** Observes all stored update snapshots. */
    fun observeAll(): Flow<List<PackUpdateInfo>> = updateStore.observeAll()

    /**
     * Checks one pack identified by [packId] and persists its snapshot.
     *
     * Returns `null` when [packId] is not present in the source registry.
     * When the device is offline, a previously stored snapshot is preserved and
     * returned untouched.
     */
    suspend fun checkPack(packId: String): PackUpdateInfo? {
        val entry = registry.byPackId(packId) ?: return null
        val previous = updateStore.find(packId)
        val result =
            if (entry !is BundledEntry && NetworkGate.blockReason(networkMonitor.current(), wifiOnly = false) != null) {
                previous ?: offlineSnapshot(entry, installedVersion(entry.packId), clock())
            } else {
                checkEntry(entry, previous)
            }
        if (result !== previous) {
            updateStore.save(result)
        }
        return result
    }

    /**
     * Runs a manual or periodic update check across eligible packs.
     *
     * When [packIds] is provided, only those packs are checked. Otherwise,
     * installed packs are checked (plus uninstalled entries when
     * [includeUninstalled] is `true`). Bundled entries are skipped because
     * they only change with an app update.
     *
     * If the network gate blocks the check (offline, or metered when
     * [wifiOnly] is `true`), no remote requests are sent and stored snapshots
     * are left intact.
     */
    suspend fun checkAll(
        packIds: Collection<String>? = null,
        includeUninstalled: Boolean = false,
        wifiOnly: Boolean = false,
    ): UpdateCheckSummary {
        val now = clock()
        if (NetworkGate.blockReason(networkMonitor.current(), wifiOnly) != null) {
            return UpdateCheckSummary(
                checkedCount = 0,
                updatesAvailable = emptyList(),
                failures = emptyList(),
                checkedAt = now,
                skippedOffline = true,
            )
        }
        val entries = selectEntries(packIds, includeUninstalled)
        val results =
            entries.map { entry ->
                val previous = updateStore.find(entry.packId)
                checkEntry(entry, previous)
            }
        if (results.isNotEmpty()) {
            updateStore.saveAll(results)
        }
        return UpdateCheckSummary(
            checkedCount = results.size,
            updatesAvailable = results.filter { it.updateAvailable },
            failures = results.filter { it.errorCode != null },
            checkedAt = now,
        )
    }

    private suspend fun selectEntries(
        packIds: Collection<String>?,
        includeUninstalled: Boolean,
    ): List<SourceEntry> {
        val candidates =
            if (packIds != null) {
                val requested = packIds.toSet()
                registry.entries.filter { it.packId in requested }
            } else if (includeUninstalled) {
                registry.entries
            } else {
                val installedIds =
                    downloadStore
                        .findInstalledPackIds()
                        .toSet()
                registry.entries.filter { it.packId in installedIds }
            }
        return candidates.filterNot { it is BundledEntry }
    }

    private suspend fun checkEntry(
        entry: SourceEntry,
        previous: PackUpdateInfo?,
    ): PackUpdateInfo {
        val now = clock()
        val installed = installedVersion(entry.packId)
        return try {
            val latest = adapters.check(entry, installed)
            val hasUpdate = installed != null && latest.version.differsFrom(installed)
            PackUpdateInfo(
                packId = entry.packId,
                sourceId = entry.id,
                status = if (hasUpdate) PackUpdateStatus.UPDATE_AVAILABLE else PackUpdateStatus.UP_TO_DATE,
                installedVersionValue = installed?.value,
                availableVersionValue = latest.version.value,
                availablePublishedAt = latest.version.publishedAt,
                availableSizeBytes = latest.version.sizeBytes ?: entry.expectedSizeBytes,
                availableSha256 = latest.version.sha256,
                resolvedUrl = latest.url,
                resolvedFileName = latest.fileName ?: entry.fileName,
                mirrors = latest.mirrors,
                checkedAt = now,
                errorCode = null,
            )
        } catch (expected: CancellationException) {
            throw expected
        } catch (expected: SourceCheckException) {
            failureSnapshot(entry, installed, previous, now, CODE_SOURCE_CHECK_FAILED)
        } catch (expected: IOException) {
            failureSnapshot(entry, installed, previous, now, CODE_IO_ERROR)
        }
    }

    private suspend fun installedVersion(packId: String): PackVersion? =
        downloadStore
            .find(packId)
            ?.takeIf { it.state == PackState.INSTALLED }
            ?.let { record ->
                PackVersion(
                    value = record.versionValue,
                    sizeBytes = record.totalBytes ?: record.expectedSizeBytes,
                    sha256 = record.expectedSha256,
                )
            }

    private fun offlineSnapshot(
        entry: SourceEntry,
        installed: PackVersion?,
        checkedAt: Long,
    ): PackUpdateInfo =
        PackUpdateInfo(
            packId = entry.packId,
            sourceId = entry.id,
            status = PackUpdateStatus.FAILED,
            installedVersionValue = installed?.value,
            checkedAt = checkedAt,
            errorCode = NetworkBlockReason.NO_NETWORK.code,
        )

    private fun failureSnapshot(
        entry: SourceEntry,
        installed: PackVersion?,
        previous: PackUpdateInfo?,
        checkedAt: Long,
        errorCode: String,
    ): PackUpdateInfo {
        val hasPreservedUpdate =
            installed != null &&
                !previous?.availableVersionValue.isNullOrBlank() &&
                previous?.availableVersionValue != installed.value
        val status =
            if (hasPreservedUpdate) PackUpdateStatus.UPDATE_AVAILABLE else PackUpdateStatus.FAILED
        return PackUpdateInfo(
            packId = entry.packId,
            sourceId = entry.id,
            status = status,
            installedVersionValue = installed?.value,
            availableVersionValue = previous?.availableVersionValue,
            availablePublishedAt = previous?.availablePublishedAt,
            availableSizeBytes = previous?.availableSizeBytes,
            availableSha256 = previous?.availableSha256,
            resolvedUrl = previous?.resolvedUrl,
            resolvedFileName = previous?.resolvedFileName,
            mirrors = previous?.mirrors.orEmpty(),
            checkedAt = checkedAt,
            errorCode = errorCode,
        )
    }

    // Note: performs one lookup per registry entry because DownloadStore has no bulk read API.
    private suspend fun DownloadStore.findInstalledPackIds(): List<String> =
        run {
            val result = mutableListOf<String>()
            registry.entries.forEach { entry ->
                if (find(entry.packId)?.state == PackState.INSTALLED) {
                    result += entry.packId
                }
            }
            result
        }

    companion object {
        /** Stable error code when a `:core:sources` adapter rejects or fails a check. */
        const val CODE_SOURCE_CHECK_FAILED: String = "source_check_failed"

        /** Stable error code when checking a source hits an I/O error. */
        const val CODE_IO_ERROR: String = "io_error"
    }
}
