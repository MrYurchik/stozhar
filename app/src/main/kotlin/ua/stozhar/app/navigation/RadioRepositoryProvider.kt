package ua.stozhar.app.navigation

import android.content.Context
import ua.stozhar.feature.tools.radio.RadioDirectoryRepository

/**
 * Process-wide provider for [RadioDirectoryRepository] (APP-505).
 *
 * Reuses the shared [StozharDatabaseProvider] handle so the radio directory
 * and guides write to the same database connection, and keeps [StozharApp]
 * callable from non-Hilt Compose tests.
 */
internal object RadioRepositoryProvider {
    @Volatile
    private var repository: RadioDirectoryRepository? = null

    fun get(context: Context): RadioDirectoryRepository {
        val existing = repository
        if (existing != null) return existing
        return synchronized(this) {
            repository ?: run {
                val appContext = context.applicationContext
                RadioDirectoryRepository(
                    assetManager = appContext.assets,
                    radioFrequencyDao = StozharDatabaseProvider.get(appContext).radioFrequencyDao(),
                ).also { repository = it }
            }
        }
    }
}
