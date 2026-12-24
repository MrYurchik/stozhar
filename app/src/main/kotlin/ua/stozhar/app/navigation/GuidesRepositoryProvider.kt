package ua.stozhar.app.navigation

import android.content.Context
import ua.stozhar.core.database.StozharDatabase
import ua.stozhar.feature.guides.data.GuideAssetRepository

/**
 * Process-wide provider for [StozharDatabase] and [GuideAssetRepository].
 *
 * Avoids opening multiple SQLite handles and keeps [StozharApp] callable from
 * non-Hilt Compose tests.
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
                val database = StozharDatabase.create(appContext)
                GuideAssetRepository(
                    assetManager = appContext.assets,
                    guideDao = database.guideDao(),
                ).also { repository = it }
            }
        }
    }
}
