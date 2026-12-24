package ua.stozhar.core.download

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker that runs periodic or manual pack update checks.
 *
 * Checks only metadata (via [PackUpdateChecker.checkAll]); it never enqueues
 * downloads for large files. When one or more updates are detected, it posts
 * a single Ukrainian notification (`R.string.update_notification_title`) so the
 * user can review the date and size and start the update manually.
 */
class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val runtime = DownloadRuntime.from(applicationContext)
        val includeUninstalled = inputData.getBoolean(KEY_INCLUDE_UNINSTALLED, false)
        val wifiOnly = inputData.getBoolean(KEY_WIFI_ONLY, true)
        val summary =
            runtime.updateChecker.checkAll(
                includeUninstalled = includeUninstalled,
                wifiOnly = wifiOnly,
            )
        if (summary.hasUpdates) {
            runtime.notifications.notifyUpdatesAvailable(summary.updatesAvailable)
        }
        return resolveUpdateCheckResult(summary, runAttemptCount)
    }

    companion object {
        /** Input key: whether to include packs that are not yet installed. */
        const val KEY_INCLUDE_UNINSTALLED: String = "includeUninstalled"

        /** Input key: whether the check requires an unmetered (Wi-Fi) network. */
        const val KEY_WIFI_ONLY: String = "wifiOnly"

        /** Output key: number of packs checked in this run. */
        const val KEY_CHECKED_COUNT: String = "checkedCount"

        /** Output key: number of packs with an available update. */
        const val KEY_UPDATES_COUNT: String = "updatesCount"

        /** Output key: number of packs whose check failed. */
        const val KEY_FAILURE_COUNT: String = "failureCount"

        /** Output key: `true` when skipped because the network gate blocked the check. */
        const val KEY_SKIPPED_OFFLINE: String = "skippedOffline"
    }
}

/** Factory and scheduler for periodic and manual update check work. */
object UpdateCheckWork {
    /** Tag attached to every update check request. */
    const val TAG: String = "stozhar_update_check"

    /** Unique WorkManager name of the periodic background update check. */
    const val PERIODIC_WORK_NAME: String = "stozhar-update-check-periodic"

    /** Unique WorkManager name of a manual one-time update check. */
    const val MANUAL_WORK_NAME: String = "stozhar-update-check-manual"

    /** Maximum number of WorkManager attempts before reporting a check failure as finished. */
    internal const val MAX_RETRY_ATTEMPTS = 3

    private const val BACKOFF_SECONDS = 30L

    /**
     * Builds the periodic update check request using [policy].
     *
     * Large packs are never auto-downloaded; the worker only fetches metadata
     * and updates the stored snapshots.
     */
    fun periodicRequest(policy: UpdateCheckPolicy = UpdateCheckPolicy()): PeriodicWorkRequest =
        PeriodicWorkRequestBuilder<UpdateCheckWorker>(policy.periodicIntervalHours, TimeUnit.HOURS)
            .setInputData(
                workDataOf(
                    UpdateCheckWorker.KEY_INCLUDE_UNINSTALLED to policy.checkUninstalledPacks,
                    UpdateCheckWorker.KEY_WIFI_ONLY to policy.wifiOnlyForPeriodic,
                ),
            ).setConstraints(
                Constraints
                    .Builder()
                    .setRequiredNetworkType(
                        if (policy.wifiOnlyForPeriodic) NetworkType.UNMETERED else NetworkType.CONNECTED,
                    ).build(),
            ).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()

    /** Builds a manual one-time update check request. */
    fun manualRequest(includeUninstalled: Boolean = false): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<UpdateCheckWorker>()
            .setInputData(
                workDataOf(
                    UpdateCheckWorker.KEY_INCLUDE_UNINSTALLED to includeUninstalled,
                    UpdateCheckWorker.KEY_WIFI_ONLY to false,
                ),
            ).setConstraints(
                Constraints
                    .Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            ).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()

    /** Schedules the periodic background update check with [ExistingPeriodicWorkPolicy.KEEP]. */
    fun schedulePeriodic(
        context: Context,
        policy: UpdateCheckPolicy = UpdateCheckPolicy(),
    ) {
        WorkManager
            .getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest(policy),
            )
    }

    /** Cancels the periodic background update check. */
    fun cancelPeriodic(context: Context) {
        WorkManager
            .getInstance(context.applicationContext)
            .cancelUniqueWork(PERIODIC_WORK_NAME)
    }

    /** Triggers a manual one-time update check immediately. */
    fun enqueueManual(
        context: Context,
        includeUninstalled: Boolean = false,
    ) {
        WorkManager
            .getInstance(context.applicationContext)
            .enqueueUniqueWork(
                MANUAL_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                manualRequest(includeUninstalled),
            )
    }
}

/**
 * Maps an [UpdateCheckSummary] and [runAttemptCount] to a WorkManager result.
 *
 * Retries with exponential backoff when at least one pack check failed online
 * and retry attempts remain; otherwise finishes with summary output data.
 */
internal fun resolveUpdateCheckResult(
    summary: UpdateCheckSummary,
    runAttemptCount: Int,
    maxRetryAttempts: Int = UpdateCheckWork.MAX_RETRY_ATTEMPTS,
): ListenableWorker.Result {
    val output =
        workDataOf(
            UpdateCheckWorker.KEY_CHECKED_COUNT to summary.checkedCount,
            UpdateCheckWorker.KEY_UPDATES_COUNT to summary.updatesAvailable.size,
            UpdateCheckWorker.KEY_FAILURE_COUNT to summary.failures.size,
            UpdateCheckWorker.KEY_SKIPPED_OFFLINE to summary.skippedOffline,
        )
    val shouldRetry =
        !summary.skippedOffline &&
            summary.failures.isNotEmpty() &&
            runAttemptCount + 1 < maxRetryAttempts
    return if (shouldRetry) {
        ListenableWorker.Result.retry()
    } else {
        ListenableWorker.Result.success(output)
    }
}
