package ua.stozhar.feature.map

import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.PowerSavePolicy
import java.util.Locale

/**
 * A validated GNSS/GPS fix received from Android's platform `LocationManager`
 * without Google Play Services.
 */
data class LocationFix(
    val point: GeoPoint,
    val accuracyMeters: Float?,
    val timestampMillis: Long,
    val provider: String,
)

/** Coarse accuracy band used for the map accuracy indicator. */
enum class AccuracyLevel {
    HIGH,
    MEDIUM,
    LOW,
    UNKNOWN,
}

/** Lifecycle state of platform GPS tracking. */
sealed interface GpsStatus {
    /** Tracking has not been requested yet. */
    data object Idle : GpsStatus

    /** Location permission was denied or revoked; manual pin remains available. */
    data object PermissionDenied : GpsStatus

    /** Device GPS provider is disabled in system settings. */
    data object ProviderDisabled : GpsStatus

    /** Listening for GPS fixes, but no fix has arrived yet. */
    data object Searching : GpsStatus

    /** Active GPS fix is available. */
    data class Tracking(
        val fix: LocationFix,
    ) : GpsStatus

    /** Device lacks a usable location service or GPS provider. */
    data class Unavailable(
        val reason: String,
    ) : GpsStatus
}

/**
 * Combined state for platform GPS tracking and the manual position pin used
 * during GPS jamming or spoofing.
 */
data class PositionState(
    val gpsStatus: GpsStatus = GpsStatus.Idle,
    val manualPosition: GeoPoint? = null,
    val isManualPinMode: Boolean = false,
    val followGps: Boolean = false,
) {
    /** Active position: manual override takes precedence over GPS. */
    val effectivePosition: GeoPoint?
        get() = manualPosition ?: (gpsStatus as? GpsStatus.Tracking)?.fix?.point

    /** True when the user has pinned a manual position. */
    val isUsingManualPosition: Boolean
        get() = manualPosition != null

    /** Horizontal accuracy in meters for the latest GPS fix, if available. */
    val currentAccuracyMeters: Float?
        get() = (gpsStatus as? GpsStatus.Tracking)?.fix?.accuracyMeters

    /** Coarse quality band for the latest GPS fix. */
    val currentAccuracyLevel: AccuracyLevel
        get() = classifyAccuracy(currentAccuracyMeters)
}

/** GPS update cadence requested from Android's platform location provider. */
data class GpsUpdateInterval(
    val minTimeMillis: Long,
    val minDistanceMeters: Float,
)

/** Threshold constants for classifying GPS accuracy and formatting coordinates. */
object PositionDefaults {
    const val HIGH_ACCURACY_METERS: Float = 20f
    const val MEDIUM_ACCURACY_METERS: Float = 100f
    const val MIN_UPDATE_TIME_MS: Long = PowerSavePolicy.NORMAL_GPS_INTERVAL_MS
    const val MIN_UPDATE_DISTANCE_METERS: Float = PowerSavePolicy.NORMAL_GPS_MIN_DISTANCE_METERS
    const val POWER_SAVE_MIN_UPDATE_TIME_MS: Long = PowerSavePolicy.POWER_SAVE_GPS_INTERVAL_MS
    const val POWER_SAVE_MIN_UPDATE_DISTANCE_METERS: Float = PowerSavePolicy.POWER_SAVE_GPS_MIN_DISTANCE_METERS
    const val FOCUS_ZOOM_LEVEL: Int = 15

    /**
     * GPS update cadence for the current power mode.
     *
     * Battery saver mode (APP-504) requests noticeably rarer fixes (every
     * 10 s / 20 m instead of 2 s / 5 m) so a long day in the field drains the
     * battery slower.
     */
    fun updateInterval(powerSaveEnabled: Boolean): GpsUpdateInterval =
        if (powerSaveEnabled) {
            GpsUpdateInterval(POWER_SAVE_MIN_UPDATE_TIME_MS, POWER_SAVE_MIN_UPDATE_DISTANCE_METERS)
        } else {
            GpsUpdateInterval(MIN_UPDATE_TIME_MS, MIN_UPDATE_DISTANCE_METERS)
        }
}

/** Maps a horizontal accuracy value in meters to an [AccuracyLevel]. */
fun classifyAccuracy(accuracyMeters: Float?): AccuracyLevel =
    when {
        accuracyMeters == null || !accuracyMeters.isFinite() || accuracyMeters < 0f -> AccuracyLevel.UNKNOWN
        accuracyMeters <= PositionDefaults.HIGH_ACCURACY_METERS -> AccuracyLevel.HIGH
        accuracyMeters <= PositionDefaults.MEDIUM_ACCURACY_METERS -> AccuracyLevel.MEDIUM
        else -> AccuracyLevel.LOW
    }

/** Returns a sanitized non-negative finite accuracy value, or `null`. */
fun normalizeAccuracyMeters(accuracyMeters: Float?): Float? = accuracyMeters?.takeIf { it.isFinite() && it >= 0f }

/** Formats a WGS84 [GeoPoint] to five decimal places for compact UI display. */
fun formatCoordinates(point: GeoPoint): String = String.format(Locale.US, "%.5f, %.5f", point.latitude, point.longitude)
