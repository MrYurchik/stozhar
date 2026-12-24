package ua.stozhar.core.llm

/**
 * Applies battery saver mode (APP-504) to a live [LlmEngine] immediately.
 *
 * The engine constructor already rejects new work while the mode is on; this
 * controller handles the work that was started before the switch: a resident
 * model is unloaded and an active generation is cancelled as soon as
 * [apply] runs while [isPowerSaveEnabled] reports `true`. Callers observe the
 * power mode (for example `PowerSaveSettings.enabled`) and call [apply] on
 * every change, so switching battery saver on stops local AI at once.
 */
class LlmPowerSaveController(
    private val engine: LlmEngine,
    private val isPowerSaveEnabled: () -> Boolean,
) {
    /**
     * Cancels a running generation and unloads a resident model when battery
     * saver is on; a no-op when the mode is off or nothing is loaded. A native
     * load that is already in flight releases itself when it completes, and a
     * concurrent load/unload wins, so this call never throws for that race.
     */
    suspend fun apply() {
        if (!isPowerSaveEnabled() || !engine.isLoaded) return
        engine.cancel()
        try {
            engine.unload()
        } catch (_: IllegalStateException) {
            // A concurrent load/unload took ownership of the engine; a load
            // re-checks power save before publishing the model as loaded.
        }
    }
}
