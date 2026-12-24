package ua.stozhar.feature.tools.compass

import kotlin.math.roundToInt

/**
 * Eight-point compass rose directions ordered clockwise from magnetic north.
 */
enum class CardinalDirection {
    N,
    NE,
    E,
    SE,
    S,
    SW,
    W,
    NW,
}

/**
 * Magnetometer / compass accuracy reported by Android sensor callbacks.
 */
enum class CompassAccuracy(
    val needsCalibration: Boolean,
) {
    UNRELIABLE(needsCalibration = true),
    LOW(needsCalibration = true),
    MEDIUM(needsCalibration = false),
    HIGH(needsCalibration = false),
    UNKNOWN(needsCalibration = true),
    ;

    companion object {
        private const val SENSOR_STATUS_UNRELIABLE = 0
        private const val SENSOR_STATUS_ACCURACY_LOW = 1
        private const val SENSOR_STATUS_ACCURACY_MEDIUM = 2
        private const val SENSOR_STATUS_ACCURACY_HIGH = 3

        /**
         * Maps an Android `SensorManager.SENSOR_STATUS_*` integer to [CompassAccuracy].
         */
        fun fromSensorAccuracy(sensorAccuracy: Int): CompassAccuracy =
            when (sensorAccuracy) {
                SENSOR_STATUS_UNRELIABLE -> UNRELIABLE
                SENSOR_STATUS_ACCURACY_LOW -> LOW
                SENSOR_STATUS_ACCURACY_MEDIUM -> MEDIUM
                SENSOR_STATUS_ACCURACY_HIGH -> HIGH
                else -> UNKNOWN
            }
    }
}

/**
 * Pure math helpers for azimuth normalization, smoothing and cardinal mapping.
 */
object CompassMath {
    const val FULL_CIRCLE_DEGREES = 360f
    const val HALF_CIRCLE_DEGREES = 180f
    const val FULL_CIRCLE_INT = 360
    const val DEFAULT_SMOOTHING_ALPHA = 0.2f

    private const val SECTOR_DEGREES = 45f
    private const val HALF_SECTOR_DEGREES = 22.5f

    /**
     * Normalizes any finite angle in degrees to the half-open interval `[0, 360)`.
     * Non-finite inputs return `null` so callers can ignore corrupt sensor samples.
     */
    fun normalizeAzimuthOrNull(degrees: Float): Float? {
        if (!degrees.isFinite()) return null
        val wrapped = degrees % FULL_CIRCLE_DEGREES
        return if (wrapped < 0f) wrapped + FULL_CIRCLE_DEGREES else wrapped
    }

    /**
     * Normalizes an angle in degrees to `[0, 360)`, falling back to `0f` for non-finite input.
     */
    fun normalizeAzimuth(degrees: Float): Float = normalizeAzimuthOrNull(degrees) ?: 0f

    /**
     * Maps an azimuth in degrees to the nearest of the eight compass directions.
     */
    fun cardinalDirection(azimuthDegrees: Float): CardinalDirection {
        val normalized = normalizeAzimuth(azimuthDegrees)
        val index = ((normalized + HALF_SECTOR_DEGREES) / SECTOR_DEGREES).toInt() % CardinalDirection.entries.size
        return CardinalDirection.entries[index]
    }

    /**
     * Signed shortest angular delta from [fromDegrees] to [toDegrees] in `[-180, 180]`.
     */
    fun shortestAngleDelta(
        fromDegrees: Float,
        toDegrees: Float,
    ): Float {
        val from = normalizeAzimuth(fromDegrees)
        val to = normalizeAzimuth(toDegrees)
        var delta = (to - from) % FULL_CIRCLE_DEGREES
        if (delta > HALF_CIRCLE_DEGREES) {
            delta -= FULL_CIRCLE_DEGREES
        } else if (delta < -HALF_CIRCLE_DEGREES) {
            delta += FULL_CIRCLE_DEGREES
        }
        return delta
    }

    /**
     * Exponential circular smoothing that wraps smoothly across the 359° / 0° boundary.
     */
    fun smoothAzimuth(
        currentDegrees: Float,
        targetDegrees: Float,
        alpha: Float = DEFAULT_SMOOTHING_ALPHA,
    ): Float {
        val clampedAlpha = alpha.coerceIn(0f, 1f)
        val delta = shortestAngleDelta(currentDegrees, targetDegrees)
        return normalizeAzimuth(currentDegrees + clampedAlpha * delta)
    }

    /**
     * Rounds an azimuth to a whole degree in `[0, 359]` (so `359.6` formats as `0`).
     */
    fun formatAzimuthDegrees(azimuthDegrees: Float): Int {
        val rounded = normalizeAzimuth(azimuthDegrees).roundToInt()
        return rounded % FULL_CIRCLE_INT
    }
}
