package ua.stozhar.feature.map

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import ua.stozhar.core.database.StozharDatabase
import ua.stozhar.core.database.dao.BookmarkDao

/**
 * Offline repository for user-saved map bookmarks backed by Room (`bookmarks` table).
 *
 * All persistence and GPX encoding/decoding work runs on [ioDispatcher] with
 * zero network access.
 */
class BookmarkRepository(
    private val bookmarkDao: BookmarkDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Emits saved bookmarks ordered by most recently updated first. */
    fun observeBookmarks(): Flow<List<MapBookmark>> =
        bookmarkDao.observeAll().map { entities ->
            entities.map { it.toBookmark() }
        }

    /** Returns all saved bookmarks once. */
    suspend fun getAll(): List<MapBookmark> =
        withContext(ioDispatcher) {
            bookmarkDao.getAll().map { it.toBookmark() }
        }

    /** Inserts or updates a bookmark. */
    suspend fun save(bookmark: MapBookmark) {
        withContext(ioDispatcher) {
            bookmarkDao.upsert(bookmark.toEntity())
        }
    }

    /** Deletes a bookmark by its stable identifier. */
    suspend fun delete(id: String): Int =
        withContext(ioDispatcher) {
            bookmarkDao.deleteById(id)
        }

    /** Exports all stored bookmarks into a GPX 1.1 XML string. */
    suspend fun exportGpx(): String =
        withContext(ioDispatcher) {
            val all = bookmarkDao.getAll().map { it.toBookmark() }
            GpxBookmarkCodec.export(all)
        }

    /** Imports bookmarks from a GPX 1.1 XML string, upserting by stable id. */
    suspend fun importGpx(xml: String): GpxImportResult =
        withContext(ioDispatcher) {
            when (val result = GpxBookmarkCodec.import(xml)) {
                is GpxImportResult.Error -> {
                    result
                }

                is GpxImportResult.Success -> {
                    if (result.bookmarks.isNotEmpty()) {
                        bookmarkDao.upsertAll(result.bookmarks.map { it.toEntity() })
                    }
                    result
                }
            }
        }
}

/**
 * Process-wide provider for [BookmarkRepository], avoiding duplicate database handles.
 */
internal object BookmarkRepositoryProvider {
    @Volatile
    private var repository: BookmarkRepository? = null

    fun get(context: Context): BookmarkRepository {
        val existing = repository
        if (existing != null) return existing
        return synchronized(this) {
            repository ?: run {
                val database = StozharDatabase.create(context.applicationContext)
                BookmarkRepository(bookmarkDao = database.bookmarkDao()).also { repository = it }
            }
        }
    }
}
