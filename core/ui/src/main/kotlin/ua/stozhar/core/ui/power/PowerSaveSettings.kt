package ua.stozhar.core.ui.power

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * App-wide battery saver switch (APP-504).
 *
 * Consumers observe [enabled] and apply the mode immediately: the map lowers
 * the GPS update cadence, `:app` stops navigation animations and the local AI
 * engine refuses work. Implementations publish every change synchronously so a
 * toggle takes effect without waiting for the next screen or process start.
 *
 * The state lives in `:core:ui` because every feature module and `:app` already
 * depend on it; keeping the store here avoids feature-to-feature dependencies.
 */
interface PowerSaveSettings {
    /** Whether battery saver mode is currently on. */
    val enabled: StateFlow<Boolean>

    /** Persists and publishes the new mode; observers update immediately. */
    fun setEnabled(enabled: Boolean)

    companion object {
        /**
         * Returns the process-wide battery saver settings for [context].
         *
         * Every module in the process receives the same instance, so a toggle
         * on the Tools tab is observed by the already running map and app
         * shell without any restart.
         */
        fun create(context: Context): PowerSaveSettings = SharedPreferencesPowerSaveSettings.get(context)
    }
}

/**
 * In-memory [PowerSaveSettings] that calls [persist] for every change.
 *
 * The published state is updated before [persist] runs so the UI reacts in the
 * same frame as the toggle; persistence therefore never delays the mode change.
 */
class MutablePowerSaveSettings(
    initialEnabled: Boolean = false,
    private val persist: (Boolean) -> Unit = {},
) : PowerSaveSettings {
    private val state = MutableStateFlow(initialEnabled)

    override val enabled: StateFlow<Boolean> = state.asStateFlow()

    override fun setEnabled(enabled: Boolean) {
        if (state.value == enabled) return
        state.value = enabled
        persist(enabled)
    }
}

/** [PowerSaveSettings] persisted in private `SharedPreferences`. */
class SharedPreferencesPowerSaveSettings private constructor(
    preferences: SharedPreferences,
) : PowerSaveSettings {
    private val delegate =
        MutablePowerSaveSettings(
            initialEnabled = preferences.getBoolean(KEY_ENABLED, DEFAULT_ENABLED),
            persist = { value -> preferences.edit { putBoolean(KEY_ENABLED, value) } },
        )

    override val enabled: StateFlow<Boolean> get() = delegate.enabled

    override fun setEnabled(enabled: Boolean) = delegate.setEnabled(enabled)

    companion object {
        internal const val PREFERENCES_NAME = "stozhar_power_save"
        internal const val KEY_ENABLED = "battery_saver_enabled"
        internal const val DEFAULT_ENABLED = false

        @Volatile
        private var instance: SharedPreferencesPowerSaveSettings? = null

        /** Returns the single persisted instance for this process. */
        fun get(context: Context): SharedPreferencesPowerSaveSettings {
            val existing = instance
            if (existing != null) return existing
            return synchronized(this) {
                instance ?: SharedPreferencesPowerSaveSettings(
                    context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE),
                ).also { instance = it }
            }
        }
    }
}
