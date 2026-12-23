package ua.stozhar.core.device

/**
 * Raw device measurements as reported by the platform, before validation.
 *
 * Values are kept exactly as read so that [DeviceCapabilityProfiler] owns all
 * normalization and [ua.stozhar.core.model.DeviceProfile] invariants stay in
 * one place. All sizes are in bytes.
 */
data class DeviceReadings(
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val supportedAbis: List<String>,
    val cpuFeatures: Set<String>,
    val freeStorageBytes: Long,
    val totalStorageBytes: Long?,
    val androidSdkInt: Int,
    val androidRelease: String?,
)
