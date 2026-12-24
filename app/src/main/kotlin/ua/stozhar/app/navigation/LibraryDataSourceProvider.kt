package ua.stozhar.app.navigation

import android.content.Context
import ua.stozhar.feature.library.data.LibraryDataSource
import ua.stozhar.feature.library.data.LibraryPreferencesStore
import ua.stozhar.feature.library.data.SharedPreferencesLibraryStore
import ua.stozhar.feature.library.data.ZimLibraryDataSource

/**
 * Process-wide provider for offline library dependencies.
 *
 * Avoids opening duplicate native libkiwix archive handles and keeps
 * [StozharApp] callable from non-Hilt Compose tests.
 */
internal object LibraryDataSourceProvider {
    @Volatile
    private var dataSource: LibraryDataSource? = null

    @Volatile
    private var preferencesStore: LibraryPreferencesStore? = null

    fun getDataSource(context: Context): LibraryDataSource {
        val existing = dataSource
        if (existing != null) return existing
        return synchronized(this) {
            dataSource ?: ZimLibraryDataSource.createDefault(context.applicationContext).also {
                dataSource = it
            }
        }
    }

    fun getPreferencesStore(context: Context): LibraryPreferencesStore {
        val existing = preferencesStore
        if (existing != null) return existing
        return synchronized(this) {
            preferencesStore ?: SharedPreferencesLibraryStore(context.applicationContext).also {
                preferencesStore = it
            }
        }
    }
}
