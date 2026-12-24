package ua.stozhar.feature.tools.battery

import ua.stozhar.core.model.PowerSavePolicy

/**
 * User-visible effect summary of battery saver mode (APP-504).
 *
 * Every effect follows [isEnabled] directly because the toggle takes effect
 * immediately: the screen never keeps a stale copy of the mode.
 */
data class BatterySaverUiState(
    val isEnabled: Boolean,
) {
    /** GPS update interval in seconds the map uses in this mode. */
    val gpsIntervalSeconds: Int
        get() = PowerSavePolicy.gpsIntervalSeconds(isEnabled)

    /** In-app animations play only while battery saver is off. */
    val animationsEnabled: Boolean
        get() = !isEnabled

    /** Local AI may load a model and generate only while battery saver is off. */
    val localAiEnabled: Boolean
        get() = !isEnabled
}
