package ua.stozhar.core.device

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import java.io.File

/**
 * Reads real device characteristics from Android APIs.
 *
 * [storageDir] and [cpuInfoFile] are injectable so the probe can be pointed at
 * a different partition or a fixture; production code uses the defaults.
 */
class AndroidDeviceProbe(
    private val context: Context,
    private val storageDir: File = Environment.getDataDirectory(),
    private val cpuInfoFile: File = File(CpuInfoParser.PROC_CPUINFO_PATH),
) : DeviceProbe {
    override fun read(): DeviceReadings {
        val memory = readMemory()
        val storage = readStorage()
        return DeviceReadings(
            totalRamBytes = memory.totalMem,
            availableRamBytes = memory.availMem,
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            cpuFeatures = readCpuFeatures(),
            freeStorageBytes = storage.first,
            totalStorageBytes = storage.second,
            androidSdkInt = Build.VERSION.SDK_INT,
            androidRelease = Build.VERSION.RELEASE,
        )
    }

    private fun readMemory(): ActivityManager.MemoryInfo {
        val activityManager =
            context.getSystemService(ActivityManager::class.java)
                ?: error("ActivityManager is not available")
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)
        return memoryInfo
    }

    private fun readStorage(): Pair<Long, Long> {
        val statFs = StatFs(storageDir.path)
        return statFs.availableBytes to statFs.totalBytes
    }

    private fun readCpuFeatures(): Set<String> {
        val cpuInfo = runCatching { cpuInfoFile.readText() }.getOrNull() ?: return emptySet()
        return CpuInfoParser.parse(cpuInfo)
    }
}
