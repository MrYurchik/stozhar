package ua.stozhar.core.download

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import ua.stozhar.core.model.PackState
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker that runs one persisted download.
 *
 * The worker is foreground-safe: it promotes itself to a foreground worker so
 * Android 12+ keeps the transfer alive while the app is in the background,
 * and if the platform refuses the promotion (background start restrictions)
 * it logs and continues as a normal background worker instead of crashing.
 * WorkManager constraints express the Wi-Fi-only toggle (`UNMETERED` versus
 * `CONNECTED`), so a download queued on mobile data waits for Wi-Fi rather
 * than failing.
 *
 * The worker input carries only the pack id; the resolved URL, mirrors,
 * version, checksum and progress live in the `downloads` row. That is why a
 * retry after process death resumes from the `.part` file instead of starting
 * over.
 */
class DownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val packId = inputData.getString(KEY_PACK_ID)
        val runtime = DownloadRuntime.from(applicationContext)
        val record = packId?.let { runtime.store.find(it) }
        return when {
            packId == null || record == null -> Result.failure()
            record.state == PackState.PAUSED -> Result.success()
            else -> runDownload(runtime, packId, record)
        }
    }

    private suspend fun runDownload(
        runtime: DownloadRuntime,
        packId: String,
        record: DownloadRecord,
    ): Result {
        runtime.store.updateAttempts(packId, runAttemptCount + 1, System.currentTimeMillis())
        trySetForeground(
            runtime.notifications.foregroundInfo(record, record.downloadedBytes, record.totalBytes),
        )
        val generation = runtime.beginRun(packId)
        val control = PauseControl()
        runtime.registerControl(packId, control)
        return try {
            val runner = DownloadRunner(runtime.engine, runtime.store)
            val listener = WorkerListener(this, runtime, record)
            val outcome =
                runner.run(
                    record = record,
                    wifiOnly = runtime.settings.wifiOnly,
                    control = control,
                    listener = listener,
                    isCurrentRun = { runtime.isCurrentRun(packId, generation) },
                )
            finish(runtime, record, generation, outcome)
        } finally {
            runtime.unregisterControl(packId, control)
        }
    }

    private suspend fun finish(
        runtime: DownloadRuntime,
        record: DownloadRecord,
        generation: Long,
        outcome: DownloadRunOutcome,
    ): Result =
        when (outcome) {
            is DownloadRunOutcome.Installed -> {
                if (runtime.isCurrentRun(record.packId, generation)) {
                    runtime.notifications.notifyFinished(record, PackState.INSTALLED)
                }
                Result.success()
            }

            is DownloadRunOutcome.Paused -> {
                Result.success()
            }

            is DownloadRunOutcome.Failed -> {
                if (outcome.failure.retryable && runAttemptCount + 1 < MAX_WORKER_ATTEMPTS) {
                    Result.retry()
                } else {
                    if (runtime.isCurrentRun(record.packId, generation)) {
                        runtime.notifications.notifyFinished(record, PackState.FAILED, outcome.failure.code)
                    }
                    Result.failure(workDataOf(KEY_ERROR_CODE to outcome.failure.code))
                }
            }
        }

    private suspend fun trySetForeground(info: ForegroundInfo) {
        try {
            setForeground(info)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            // Android 12+ may reject foreground promotion when the app is in
            // the background; the resumable download continues as regular work.
            Log.w(TAG, "Foreground promotion was rejected; continuing in the background", e)
        }
    }

    /**
     * Refreshes the foreground notification at most once per second and
     * publishes byte progress for UI observers of the work.
     */
    private class WorkerListener(
        private val worker: DownloadWorker,
        private val runtime: DownloadRuntime,
        private val record: DownloadRecord,
    ) : DownloadRunListener {
        private var lastForegroundAt: Long = 0L

        override suspend fun onProgress(
            record: DownloadRecord,
            downloadedBytes: Long,
            totalBytes: Long?,
        ) {
            val now = System.currentTimeMillis()
            if (now - lastForegroundAt >= FOREGROUND_UPDATE_INTERVAL_MS) {
                lastForegroundAt = now
                val current =
                    record.copy(downloadedBytes = downloadedBytes, totalBytes = totalBytes ?: record.totalBytes)
                worker.trySetForeground(runtime.notifications.foregroundInfo(current, downloadedBytes, totalBytes))
            }
            worker.setProgress(
                workDataOf(
                    KEY_PROGRESS_BYTES to downloadedBytes,
                    KEY_TOTAL_BYTES to (totalBytes ?: UNKNOWN_TOTAL),
                ),
            )
        }

        override suspend fun onState(
            state: PackState,
            record: DownloadRecord,
        ) {
            if (state == PackState.VERIFYING) {
                worker.trySetForeground(
                    runtime.notifications.foregroundInfo(
                        record = record,
                        downloadedBytes = record.downloadedBytes,
                        totalBytes = record.totalBytes,
                        state = PackState.VERIFYING,
                    ),
                )
            }
        }

        private companion object {
            const val FOREGROUND_UPDATE_INTERVAL_MS = 1_000L
            const val UNKNOWN_TOTAL = -1L
        }
    }

    companion object {
        /** Input data key that identifies the download row. */
        const val KEY_PACK_ID: String = "packId"

        /** Output data key that carries the failure code of an unsuccessful run. */
        const val KEY_ERROR_CODE: String = "errorCode"

        /** Progress data key with the bytes written so far. */
        const val KEY_PROGRESS_BYTES: String = "progressBytes"

        /** Progress data key with the total bytes, or `-1` when unknown. */
        const val KEY_TOTAL_BYTES: String = "totalBytes"

        private const val TAG = "DownloadWorker"
        private const val MAX_WORKER_ATTEMPTS = 3
    }
}

/** Factory for the WorkManager request of a pack download. */
object DownloadWork {
    /** Tag attached to every download request. */
    const val TAG: String = "stozhar_download"

    private const val UNIQUE_NAME_PREFIX = "stozhar-download-"
    private const val BACKOFF_SECONDS = 30L

    /** Unique WorkManager name of the download of [packId]. */
    fun uniqueWorkName(packId: String): String = UNIQUE_NAME_PREFIX + packId

    /**
     * Builds the one-time request for [packId]. [wifiOnly] maps to the
     * `UNMETERED` network constraint; otherwise any connected network is
     * accepted.
     */
    fun request(
        packId: String,
        wifiOnly: Boolean,
    ): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.KEY_PACK_ID to packId))
            .setConstraints(
                Constraints
                    .Builder()
                    .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                    .build(),
            ).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()

    /** Enqueues or replaces the unique work of [packId]. */
    fun enqueue(
        context: Context,
        packId: String,
        wifiOnly: Boolean,
        policy: ExistingWorkPolicy,
    ) {
        WorkManager
            .getInstance(context.applicationContext)
            .enqueueUniqueWork(uniqueWorkName(packId), policy, request(packId, wifiOnly))
    }

    /** Cancels the unique work of [packId]; the `.part` file is kept on disk. */
    fun cancel(
        context: Context,
        packId: String,
    ) {
        WorkManager
            .getInstance(context.applicationContext)
            .cancelUniqueWork(uniqueWorkName(packId))
    }
}
