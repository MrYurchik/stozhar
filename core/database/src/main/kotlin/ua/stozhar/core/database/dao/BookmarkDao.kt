package ua.stozhar.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ua.stozhar.core.database.entity.BookmarkEntity

/**
 * Read and write access to the `bookmarks` table (APP-308).
 */
@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY updatedAtEpochMs DESC, name, id")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY updatedAtEpochMs DESC, name, id")
    suspend fun getAll(): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE id = :id")
    suspend fun getById(id: String): BookmarkEntity?

    @Upsert
    suspend fun upsert(bookmark: BookmarkEntity)

    @Upsert
    suspend fun upsertAll(bookmarks: List<BookmarkEntity>)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("SELECT COUNT(*) FROM bookmarks")
    suspend fun count(): Int
}
