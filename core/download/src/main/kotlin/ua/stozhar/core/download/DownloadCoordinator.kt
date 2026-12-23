package ua.stozhar.core.download

import android.content.Context
import androidx.work.ExistingWorkPolicy
import kotlinx.coroutines.flow.Flow
import ua.stozhar.core.model.PackState

/**
 * Public entry point for starting, pausing, resuming and cancelling pack
 * downloads.
 *
 * The coordinator persists the queue state in [DownloadStore] and delegates
 * scheduling to WorkManager under a stable unique work name per pack
 * (`stozhar-download-<packId>`):
 *
 * - [enqueue] stores a queued record and replaces any previous work; when the
 *   requested spec differs from the stored one (a new version or file), the
 *   stale `.part` file is removed.
 * - [pause] asks the running engine to stop at the next chunk boundary and
 *   cancels the unique work; the `.part` file stays on disk.
 * - [resume] queues the same work again (`REPLACE`, so a cancelled pause can
 *   never swallow the resume); the worker resumes from the `.part` file with
 *   an HTTP `Range` request.
 * - [cancel] cancels the work, deletes the `.part` file and removes the row.
 *
 * The Wi-Fi-only toggle lives here as [wifiOnly]/[setWifiOnly] and is applied
 * to every newly enqueued request.
 */
class DownloadCoordinator(
    context: Context,
    private val runtime: DownloadRuntime,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val appContext: Context = context.applicationContext

    /** Whether downloads are restricted to Wi-Fi (unmetered) networks. */
    val wifiOnly: Boolean
        get() = runtime.settings.wifiOnly

    /** Persists the Wi-Fi-only toggle and uses it for future requests. */
    fun setWifiOnly(enabled: Boolean) {
        runtime.settings.wifiOnly = enabled
    }

    /** Starts (or restarts) the download described by [spec]. */
    suspend fun enqueue(spec: DownloadSpec) {
        runtime.invalidateRun(spec.packId)
        val previous = runtime.store.find(spec.packId)
        if (previous != null && previous.toSpec() != spec) {
            val previousSpec = previous.toSpec()
            runtime.storage.deletePart(previousSpec)
            if (previousSpec.fileName != spec.fileName) {
                runtime.storage.deletePart(spec)
            }
        }
        runtime.store.upsert(DownloadRecord.fromSpec(spec, state = PackState.QUEUED, updatedAt = clock()))
        DownloadWork.enqueue(appContext, spec.packId, runtime.settings.wifiOnly, ExistingWorkPolicy.REPLACE)
    }

    /**
     * Pauses the download of [packId]. A running transfer stops at the next
     * chunk boundary; the stored row is marked `PAUSED` immediately so the UI
     * reflects the pause even before the worker observes the cancellation.
     */
    suspend fun pause(packId: String) {
        val generation = runtime.invalidateRun(packId)
        runtime.pauseControl(packId)?.requestPause()
        DownloadWork.cancel(appContext, packId)
        val record = runtime.store.find(packId)
        if (record != null && record.state != PackState.INSTALLED && runtime.isCurrentRun(packId, generation)) {
            val partBytes = runtime.storage.partSize(record.toSpec())
            val total = record.totalBytes
            val downloaded = if (total != null) minOf(partBytes, total) else partBytes
            val now = clock()
            runtime.store.updateProgress(packId, downloaded, total, now)
            if (runtime.isCurrentRun(packId, generation)) {
                runtime.store.updateState(packId, PackState.PAUSED, null, now)
            }
        }
    }

    /** Resumes a paused or failed download of [packId] from its `.part` file. */
    suspend fun resume(packId: String) {
        val generation = runtime.invalidateRun(packId)
        val record = runtime.store.find(packId)
        if (record != null && record.state != PackState.INSTALLED && runtime.isCurrentRun(packId, generation)) {
            val now = clock()
            runtime.store.updateProgress(packId, record.downloadedBytes, record.totalBytes, now)
            if (runtime.isCurrentRun(packId, generation)) {
                runtime.store.updateState(packId, PackState.QUEUED, null, now)
                DownloadWork.enqueue(appContext, packId, runtime.settings.wifiOnly, ExistingWorkPolicy.REPLACE)
            }
        }
    }

    /** Retries a failed download; the `.part` file is reused when present. */
    suspend fun retry(packId: String) = resume(packId)

    /** Cancels the download of [packId] and deletes its `.part` file and row. */
    suspend fun cancel(packId: String) {
        runtime.invalidateRun(packId)
        runtime.pauseControl(packId)?.requestPause()
        DownloadWork.cancel(appContext, packId)
        runtime.store.find(packId)?.let { record -> runtime.storage.deletePart(record.toSpec()) }
        runtime.store.delete(packId)
    }

    /** Observes the stored download of [packId] (for the packs screen). */
    fun observe(packId: String): Flow<DownloadRecord?> = runtime.store.observe(packId)

    /** Observes every stored download (for the packs screen). */
    fun observeAll(): Flow<List<DownloadRecord>> = runtime.store.observeAll()
}
