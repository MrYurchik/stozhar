package ua.stozhar.core.llm.benchmark

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager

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
        val stat = debugMemory.memoryStats[TOTAL_RSS_KEY]?.toLongOrNull()
        return stat ?: debugMemory.totalPrivateDirty.toLong() + debugMemory.totalSharedDirty.toLong()
    }

    private companion object {
        const val INVALID_VALUE = -1
        const val TENTHS_OF_DEGREE = 10f
        const val PERCENT_MULTIPLIER = 100
        const val THERMAL_STATUS_NONE_COMPAT = 0
        const val TOTAL_RSS_KEY = "total-rss"
        const val UNKNOWN = "unknown"
    }
}
