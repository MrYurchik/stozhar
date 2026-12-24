package ua.stozhar.core.download

import androidx.work.BackoffPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class UpdateCheckWorkTest {
    @Test
    fun `periodicRequest uses unmetered wifi constraint and policy input data`() {
        val request = UpdateCheckWork.periodicRequest(UpdateCheckPolicy())
        val spec = request.workSpec

        assertEquals(NetworkType.UNMETERED, spec.constraints.requiredNetworkType)
        assertTrue(spec.input.getBoolean(UpdateCheckWorker.KEY_WIFI_ONLY, false))
        assertFalse(spec.input.getBoolean(UpdateCheckWorker.KEY_INCLUDE_UNINSTALLED, true))
        assertEquals(BackoffPolicy.EXPONENTIAL, spec.backoffPolicy)
        assertEquals(TimeUnit.SECONDS.toMillis(30L), spec.backoffDelayDuration)
        assertTrue(request.tags.contains(UpdateCheckWork.TAG))
        assertFalse(request.tags.contains(DownloadWork.TAG))
    }

    @Test
    fun `periodicRequest respects wifiOnly false and includeUninstalled true`() {
        val policy =
            UpdateCheckPolicy(
                periodicIntervalHours = 6L,
                wifiOnlyForPeriodic = false,
                checkUninstalledPacks = true,
            )
        val request = UpdateCheckWork.periodicRequest(policy)
        val spec = request.workSpec

        assertEquals(NetworkType.CONNECTED, spec.constraints.requiredNetworkType)
        assertFalse(spec.input.getBoolean(UpdateCheckWorker.KEY_WIFI_ONLY, true))
        assertTrue(spec.input.getBoolean(UpdateCheckWorker.KEY_INCLUDE_UNINSTALLED, false))
        assertFalse(request.tags.contains(DownloadWork.TAG))
    }

    @Test
    fun `manualRequest connects on any network and never tags as download work`() {
        val request = UpdateCheckWork.manualRequest(includeUninstalled = true)
        val spec = request.workSpec

        assertEquals(NetworkType.CONNECTED, spec.constraints.requiredNetworkType)
        assertFalse(spec.input.getBoolean(UpdateCheckWorker.KEY_WIFI_ONLY, true))
        assertTrue(spec.input.getBoolean(UpdateCheckWorker.KEY_INCLUDE_UNINSTALLED, false))
        assertEquals(BackoffPolicy.EXPONENTIAL, spec.backoffPolicy)
        assertTrue(request.tags.contains(UpdateCheckWork.TAG))
        assertFalse(request.tags.contains(DownloadWork.TAG))
    }

    @Test
    fun `resolveUpdateCheckResult retries transient failures up to max attempts`() {
        val failedInfo =
            PackUpdateInfo(
                packId = "map-ukraine",
                sourceId = "mapsforge-map-ukraine",
                status = PackUpdateStatus.FAILED,
                checkedAt = 1L,
                errorCode = PackUpdateChecker.CODE_IO_ERROR,
            )
        val summaryWithFailure =
            UpdateCheckSummary(
                checkedCount = 1,
                updatesAvailable = emptyList(),
                failures = listOf(failedInfo),
                checkedAt = 1L,
            )

        assertEquals(ListenableWorker.Result.retry(), resolveUpdateCheckResult(summaryWithFailure, runAttemptCount = 0))
        assertEquals(ListenableWorker.Result.retry(), resolveUpdateCheckResult(summaryWithFailure, runAttemptCount = 1))

        val finalResult = resolveUpdateCheckResult(summaryWithFailure, runAttemptCount = 2)
        assertTrue(finalResult is ListenableWorker.Result.Success)
        val finalOutput = (finalResult as ListenableWorker.Result.Success).outputData
        assertEquals(1, finalOutput.getInt(UpdateCheckWorker.KEY_CHECKED_COUNT, -1))
        assertEquals(1, finalOutput.getInt(UpdateCheckWorker.KEY_FAILURE_COUNT, -1))
        assertFalse(finalOutput.getBoolean(UpdateCheckWorker.KEY_SKIPPED_OFFLINE, true))
    }

    @Test
    fun `resolveUpdateCheckResult succeeds without retry when offline or healthy`() {
        val offlineSummary =
            UpdateCheckSummary(
                checkedCount = 0,
                updatesAvailable = emptyList(),
                failures = emptyList(),
                checkedAt = 1L,
                skippedOffline = true,
            )
        val offlineResult = resolveUpdateCheckResult(offlineSummary, runAttemptCount = 0)
        assertTrue(offlineResult is ListenableWorker.Result.Success)
        assertTrue(
            (offlineResult as ListenableWorker.Result.Success)
                .outputData
                .getBoolean(UpdateCheckWorker.KEY_SKIPPED_OFFLINE, false),
        )

        val healthySummary =
            UpdateCheckSummary(
                checkedCount = 2,
                updatesAvailable = emptyList(),
                failures = emptyList(),
                checkedAt = 2L,
            )
        val healthyResult = resolveUpdateCheckResult(healthySummary, runAttemptCount = 0)
        assertTrue(healthyResult is ListenableWorker.Result.Success)
        assertEquals(
            2,
            (healthyResult as ListenableWorker.Result.Success)
                .outputData
                .getInt(UpdateCheckWorker.KEY_CHECKED_COUNT, -1),
        )
    }
}
