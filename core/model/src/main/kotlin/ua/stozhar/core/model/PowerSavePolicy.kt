package ua.stozhar.core.model

/**
 * Shared policy values for battery saver mode (APP-504).
 *
 * Battery saver is a single app-wide switch: GPS fixes arrive less often,
 * in-app animations are disabled and local AI is turned off. The numbers and
 * the block message live in `:core:model` so the map, the tools screen, the
 * app shell and the AI engine agree on one policy without feature modules
 * depending on each other.
 */
object PowerSavePolicy {
    /** GPS update interval while battery saver is off, in milliseconds. */
    const val NORMAL_GPS_INTERVAL_MS: Long = 2_000L

    /** GPS update interval while battery saver is on, in milliseconds. */
    const val POWER_SAVE_GPS_INTERVAL_MS: Long = 10_000L

    /** Minimum distance between GPS fixes while battery saver is off, in meters. */
    const val NORMAL_GPS_MIN_DISTANCE_METERS: Float = 5f

    /** Minimum distance between GPS fixes while battery saver is on, in meters. */
    const val POWER_SAVE_GPS_MIN_DISTANCE_METERS: Float = 20f

    /** Error message used when battery saver blocks a local AI request. */
    const val LOCAL_AI_DISABLED_MESSAGE: String = "Local AI is disabled while battery saver mode is on"

    private const val MILLIS_PER_SECOND: Long = 1_000L

    /** GPS update interval in milliseconds for the current power mode. */
    fun gpsIntervalMillis(powerSaveEnabled: Boolean): Long =
        if (powerSaveEnabled) POWER_SAVE_GPS_INTERVAL_MS else NORMAL_GPS_INTERVAL_MS

    /** Minimum GPS update distance in meters for the current power mode. */
    fun gpsMinDistanceMeters(powerSaveEnabled: Boolean): Float =
        if (powerSaveEnabled) POWER_SAVE_GPS_MIN_DISTANCE_METERS else NORMAL_GPS_MIN_DISTANCE_METERS

    /** GPS update interval in whole seconds, for user-facing text. */
    fun gpsIntervalSeconds(powerSaveEnabled: Boolean): Int =
        (gpsIntervalMillis(powerSaveEnabled) / MILLIS_PER_SECOND).toInt()
}
