package ua.stozhar.core.model

/** Android CPU ABIs relevant to model recommendations and pack selection. */
enum class Abi(
    val androidName: String,
) {
    ARM64_V8A("arm64-v8a"),
    ARMEABI_V7A("armeabi-v7a"),
    X86_64("x86_64"),
    X86("x86"),
    UNKNOWN("unknown"),
    ;

    companion object {
        /** Resolves an Android `Build.SUPPORTED_ABIS` entry, falling back to [UNKNOWN]. */
        fun fromAndroidName(name: String): Abi =
            entries.firstOrNull { it.androidName.equals(name.trim(), ignoreCase = true) } ?: UNKNOWN
    }
}

/**
 * Snapshot of the device characteristics used for pack and AI model
 * recommendations. All sizes are in bytes.
 */
data class DeviceProfile(
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val abi: Abi,
    val freeStorageBytes: Long,
    val androidSdkInt: Int,
    val cpuFeatures: Set<String> = emptySet(),
    val totalStorageBytes: Long? = null,
    val androidRelease: String? = null,
) {
    init {
        require(totalRamBytes > 0) { "Total RAM must be positive" }
        require(availableRamBytes in 0..totalRamBytes) {
            "Available RAM must be between zero and total RAM"
        }
        require(freeStorageBytes >= 0) { "Free storage must not be negative" }
        require(totalStorageBytes == null || totalStorageBytes >= freeStorageBytes) {
            "Total storage must not be less than free storage"
        }
        require(androidSdkInt >= 1) { "Android SDK level must be positive" }
        require(cpuFeatures.none { it.isBlank() }) { "CPU feature names must not be blank" }
    }
}
