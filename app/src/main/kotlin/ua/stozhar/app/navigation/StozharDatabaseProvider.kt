package ua.stozhar.app.navigation

import android.content.Context
import ua.stozhar.core.database.StozharDatabase

/**
 * Process-wide single [StozharDatabase] instance shared by every feature.
 *
 * Opening one Room handle avoids duplicate SQLite connections from the guides
 * and radio directory providers and keeps [StozharApp] callable from non-Hilt
 * Compose tests.
 */
internal object StozharDatabaseProvider {
    @Volatile
    private var database: StozharDatabase? = null

    fun get(context: Context): StozharDatabase {
        val existing = database
        if (existing != null) return existing
        return synchronized(this) {
            database ?: StozharDatabase.create(context.applicationContext).also {
                database = it
            }
        }
    }
}
