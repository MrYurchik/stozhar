package ua.stozhar.core.download

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * User-facing download preferences.
 *
 * The Wi-Fi-only toggle is stored in `SharedPreferences` so it survives
 * process death and is read by the worker when it decides the WorkManager
 * `NetworkType` constraint and the in-engine [NetworkGate] check. The default
 * is Wi-Fi-only, because packs can be hundreds of megabytes.
 */
class DownloadSettings private constructor(
    private val preferences: SharedPreferences,
) {
    /** Whether downloads may run only on Wi-Fi (unmetered transport). */
    var wifiOnly: Boolean
        get() = preferences.getBoolean(KEY_WIFI_ONLY, DEFAULT_WIFI_ONLY)
        set(value) {
            preferences.edit { putBoolean(KEY_WIFI_ONLY, value) }
        }

    companion object {
        internal const val KEY_WIFI_ONLY = "wifi_only"
        internal const val DEFAULT_WIFI_ONLY = true
        private const val PREFERENCES_NAME = "stozhar_download_settings"

        /** Opens the settings for the application context of [context]. */
        fun create(context: Context): DownloadSettings =
            DownloadSettings(
                context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE),
            )
    }
}
