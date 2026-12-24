package ua.stozhar.core.llm.benchmark

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import java.io.File
import java.io.IOException

/**
 * Android implementation of [BenchmarkMetricsSampler] using public platform
 * APIs only (no root, no special permissions, fully offline).
 */
class AndroidBenchmarkMetricsSampler(
    private val context: Context,
) : BenchmarkMetricsSampler {
    override fun sampleMemory(): MemorySnapshot {
        val activityManager = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val debugMemory = Debug.MemoryInfo()
        Debug.getMemoryInfo(debugMemory)
        val totalRssKb = readTotalRssKb(debugMemory)

        return MemorySnapshot(
            totalPssKb = debugMemory.totalPss.toLong(),
            totalRssKb = totalRssKb,
            availMemBytes = memInfo.availMem,
            totalMemBytes = memInfo.totalMem,
            lowMemory = memInfo.lowMemory,
        )
    }

    override fun sampleThermal(): ThermalSnapshot {
        val thermalCode =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val powerManager = context.getSystemService(PowerManager::class.java)
                powerManager?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
            } else {
                THERMAL_STATUS_NONE_COMPAT
            }
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, INVALID_VALUE) ?: INVALID_VALUE
        val batteryTempCelsius = if (rawTemp > 0) rawTemp / TENTHS_OF_DEGREE else null
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, INVALID_VALUE) ?: INVALID_VALUE
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, INVALID_VALUE) ?: INVALID_VALUE
        val batteryPercent =
            if (level >= 0 && scale > 0) {
                (level * PERCENT_MULTIPLIER) / scale
            } else {
                null
            }

        return ThermalSnapshot(
            thermalStatusCode = thermalCode,
            thermalStatusLabel = BenchmarkMetrics.thermalStatusLabel(thermalCode),
            batteryTempCelsius = batteryTempCelsius,
            batteryLevelPercent = batteryPercent,
        )
    }

    override fun sampleDevice(): DeviceSnapshot {
        val activityManager = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        return DeviceSnapshot(
            manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { UNKNOWN },
            model = Build.MODEL.orEmpty().ifBlank { UNKNOWN },
            androidRelease =
                Build.VERSION.RELEASE
                    .orEmpty()
                    .ifBlank { UNKNOWN },
            sdkInt = Build.VERSION.SDK_INT,
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            totalRamBytes = memInfo.totalMem,
            availableCores = Runtime.getRuntime().availableProcessors(),
        )
    }

    private fun readTotalRssKb(debugMemory: Debug.MemoryInfo): Long {
        val procRss = readProcessRssKb(SMAPS_ROLLUP_FILE, STATUS_FILE)
        if (procRss > 0L) {
            return procRss
        }
        return debugMemory.totalPrivateDirty.toLong() + debugMemory.totalSharedDirty.toLong()
    }

    internal companion object {
        private const val INVALID_VALUE = -1
        private const val TENTHS_OF_DEGREE = 10f
        private const val PERCENT_MULTIPLIER = 100
        private const val THERMAL_STATUS_NONE_COMPAT = 0
        private const val UNKNOWN = "unknown"
        private const val RSS_PREFIX = "Rss:"
        private const val VM_RSS_PREFIX = "VmRSS:"
        private val SMAPS_ROLLUP_FILE = File("/proc/self/smaps_rollup")
        private val STATUS_FILE = File("/proc/self/status")

        /**
         * Reads total process RSS (including clean file-backed mmap pages) from
         * `/proc/self/smaps_rollup` (`Rss:`), falling back to `/proc/self/status` (`VmRSS:`).
         */
        internal fun readProcessRssKb(
            smapsRollupFile: File,
            statusFile: File,
        ): Long {
            val smapsRss = readProcValueKb(smapsRollupFile, RSS_PREFIX)
            if (smapsRss > 0L) {
                return smapsRss
            }
            return readProcValueKb(statusFile, VM_RSS_PREFIX)
        }

        internal fun readProcValueKb(
            file: File,
            prefix: String,
        ): Long =
            try {
                file.useLines { lines -> parseProcValueKb(lines, prefix) }
            } catch (_: IOException) {
                0L
            }

        internal fun parseProcValueKb(
            lines: Sequence<String>,
            prefix: String,
        ): Long =
            lines
                .firstOrNull { it.startsWith(prefix) }
                ?.substringAfter(':')
                ?.trim()
                ?.substringBefore(' ')
                ?.substringBefore('\t')
                ?.toLongOrNull()
                ?.takeIf { it >= 0L }
                ?: 0L
    }
}
