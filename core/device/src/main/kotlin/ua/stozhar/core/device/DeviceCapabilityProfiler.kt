package ua.stozhar.core.device

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.stozhar.core.model.Abi
import ua.stozhar.core.model.DeviceProfile
import java.util.Locale

/**
 * Turns raw platform readings into a validated [DeviceProfile].
 *
 * Platform reports are normalized where vendors are known to be inconsistent:
 * available RAM is clamped to total RAM, negative storage values become zero,
 * CPU feature names are trimmed and lowercased, and an impossible total
 * storage value is dropped instead of failing the whole profile.
 */
class DeviceCapabilityProfiler(
    private val probe: DeviceProbe,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Reads the device off the main thread and returns its capability profile. */
    suspend fun profile(): DeviceProfile = withContext(ioDispatcher) { toProfile(probe.read()) }

    private fun toProfile(readings: DeviceReadings): DeviceProfile {
        require(readings.totalRamBytes > 0L) {
            "Total RAM must be positive, was ${readings.totalRamBytes}"
        }
        val freeStorageBytes = readings.freeStorageBytes.coerceAtLeast(0L)
        val totalStorageBytes =
            readings.totalStorageBytes?.takeIf { it >= freeStorageBytes }
        return DeviceProfile(
            totalRamBytes = readings.totalRamBytes,
            availableRamBytes = readings.availableRamBytes.coerceIn(0L, readings.totalRamBytes),
            abi = resolveAbi(readings.supportedAbis),
            freeStorageBytes = freeStorageBytes,
            androidSdkInt = readings.androidSdkInt,
            cpuFeatures = sanitizeCpuFeatures(readings.cpuFeatures),
            totalStorageBytes = totalStorageBytes,
            androidRelease = readings.androidRelease?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    private fun resolveAbi(supportedAbis: List<String>): Abi =
        supportedAbis
            .asSequence()
            .map { Abi.fromAndroidName(it) }
            .firstOrNull { it != Abi.UNKNOWN }
            ?: Abi.UNKNOWN

    private fun sanitizeCpuFeatures(features: Set<String>): Set<String> =
        features
            .asSequence()
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .toSet()
}
