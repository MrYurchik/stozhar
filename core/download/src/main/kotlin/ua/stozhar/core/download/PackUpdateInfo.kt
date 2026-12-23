package ua.stozhar.core.download

import java.time.Instant

/** Outcome of comparing an installed pack version with its remote source. */
enum class PackUpdateStatus {
    /** The remote version matches the installed version (or the pack is not installed yet). */
    UP_TO_DATE,

    /** The remote source reports a version token different from the installed version. */
    UPDATE_AVAILABLE,

    /** Checking the source failed due to a network, HTTP or parsing error. */
    FAILED,
}

/**
 * Persisted snapshot of the latest update check for one pack.
 *
 * Carries the publication date and size reported by `:core:sources` so the
 * packs screen can display what changed without downloading the payload.
 * [toDownloadSpec] builds a download request only when the user explicitly
 * chooses to update; the update checker never starts downloads on its own.
 */
data class PackUpdateInfo(
    val packId: String,
    val sourceId: String,
    val status: PackUpdateStatus,
    val installedVersionValue: String? = null,
    val availableVersionValue: String? = null,
    val availablePublishedAt: Instant? = null,
    val availableSizeBytes: Long? = null,
    val availableSha256: String? = null,
    val resolvedUrl: String? = null,
    val resolvedFileName: String? = null,
    val mirrors: List<String> = emptyList(),
    val checkedAt: Long = 0L,
    val errorCode: String? = null,
) {
    init {
        require(packId.isNotBlank()) { "Pack id must not be blank" }
        require(sourceId.isNotBlank()) { "Source id must not be blank" }
        require(availableSizeBytes == null || availableSizeBytes >= 0L) {
            "Available size must not be negative"
        }
    }

    /** True when the remote source offers a newer/different version than the installed one. */
    val updateAvailable: Boolean
        get() = status == PackUpdateStatus.UPDATE_AVAILABLE

    /**
     * Converts this available update into a [DownloadSpec] when all required
     * download fields are present, or returns `null` otherwise.
     */
    fun toDownloadSpec(): DownloadSpec? {
        val version = availableVersionValue?.takeIf { it.isNotBlank() }
        val url = resolvedUrl?.takeIf { it.isNotBlank() }
        val fileName = resolvedFileName?.takeIf { it.isNotBlank() }
        return if (version != null && url != null && fileName != null) {
            DownloadSpec(
                packId = packId,
                sourceId = sourceId,
                url = url,
                mirrors = mirrors,
                fileName = fileName,
                versionValue = version,
                validator = version,
                expectedSha256 = availableSha256,
                expectedSizeBytes = availableSizeBytes,
            )
        } else {
            null
        }
    }
}

/** Aggregated result of one manual or periodic update check pass. */
data class UpdateCheckSummary(
    val checkedCount: Int,
    val updatesAvailable: List<PackUpdateInfo>,
    val failures: List<PackUpdateInfo>,
    val checkedAt: Long,
    val skippedOffline: Boolean = false,
) {
    /** True when at least one installed pack has an update ready. */
    val hasUpdates: Boolean
        get() = updatesAvailable.isNotEmpty()
}

/**
 * Scheduling and safety policy for pack update checks.
 *
 * By design [autoDownloadEnabled] defaults to `false`: large offline packs
 * (hundreds of megabytes to gigabytes) are never downloaded automatically
 * during background or manual update checks.
 */
data class UpdateCheckPolicy(
    val periodicIntervalHours: Long = DEFAULT_INTERVAL_HOURS,
    val wifiOnlyForPeriodic: Boolean = true,
    val autoDownloadEnabled: Boolean = false,
    val checkUninstalledPacks: Boolean = false,
) {
    init {
        require(periodicIntervalHours >= MIN_INTERVAL_HOURS) {
            "Periodic update interval must be at least $MIN_INTERVAL_HOURS hour(s)"
        }
    }

    companion object {
        /** Default interval between background update checks (24 hours). */
        const val DEFAULT_INTERVAL_HOURS: Long = 24L

        /** Minimum allowed interval in hours. */
        const val MIN_INTERVAL_HOURS: Long = 1L
    }
}
