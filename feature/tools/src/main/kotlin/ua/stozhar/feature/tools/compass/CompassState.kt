package ua.stozhar.feature.tools.compass

/**
 * Single sample emitted by a [CompassSensorSource].
 */
data class CompassReading(
    val azimuthDegrees: Float,
    val accuracy: CompassAccuracy,
    val fieldStrengthMicroTesla: Float? = null,
)

/**
 * UI state for the compass tool screen.
 */
sealed interface CompassUiState {
    /** Hardware sensors exist and the app is waiting for the first sample. */
    data object Loading : CompassUiState

    /** Required magnetometer (or paired orientation sensor) is missing on this device. */
    data object Unavailable : CompassUiState

    /** Live compass reading from device sensors. */
    data class Active(
        val azimuthDegrees: Float,
        val cardinal: CardinalDirection,
        val accuracy: CompassAccuracy,
        val fieldStrengthMicroTesla: Float? = null,
    ) : CompassUiState
}

/**
 * Converts a [CompassReading] into an [CompassUiState.Active] state.
 */
fun CompassReading.toUiState(): CompassUiState.Active {
    val normalized = CompassMath.normalizeAzimuth(azimuthDegrees)
    return CompassUiState.Active(
        azimuthDegrees = normalized,
        cardinal = CompassMath.cardinalDirection(normalized),
        accuracy = accuracy,
        fieldStrengthMicroTesla = fieldStrengthMicroTesla?.takeIf { it.isFinite() },
    )
}
