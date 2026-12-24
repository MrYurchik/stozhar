package ua.stozhar.app.navigation

import android.content.Context
import ua.stozhar.feature.guides.data.GuideAssetRepository

/**
 * Process-wide provider for [GuideAssetRepository].
 *
 * Avoids opening multiple SQLite handles and keeps [StozharApp] callable from
 * non-Hilt Compose tests. The database handle comes from the shared
 * [StozharDatabaseProvider].
 */
internal object GuidesRepositoryProvider {
    @Volatile
    private var repository: GuideAssetRepository? = null

    fun get(context: Context): GuideAssetRepository {
        val existing = repository
        if (existing != null) return existing
        return synchronized(this) {
            repository ?: run {
                val appContext = context.applicationContext
                GuideAssetRepository(
                    assetManager = appContext.assets,
                    guideDao = StozharDatabaseProvider.get(appContext).guideDao(),
                ).also { repository = it }
            }
        }
    }
}
