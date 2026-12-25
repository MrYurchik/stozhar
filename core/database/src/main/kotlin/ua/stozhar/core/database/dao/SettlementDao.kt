package ua.stozhar.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteQuery
import ua.stozhar.core.database.entity.SettlementEntity

/**
 * Read and write access to the `settlements` table for offline GeoNames search.
 *
 * Search methods use raw queries because Room cannot validate FTS5 virtual
 * tables at compile time; build queries with
 * [ua.stozhar.core.database.search.SettlementSearch].
 */
@Dao
interface SettlementDao {
    @Upsert
    suspend fun upsertAll(settlements: List<SettlementEntity>)

    @Query("SELECT * FROM settlements WHERE id = :id")
    suspend fun findById(id: Long): SettlementEntity?

    @Query("SELECT COUNT(*) FROM settlements WHERE sourceId = :sourceId")
    suspend fun countBySource(sourceId: String): Int

    @Query("DELETE FROM settlements WHERE sourceId = :sourceId")
    suspend fun deleteBySource(sourceId: String)

    @RawQuery(observedEntities = [SettlementEntity::class])
    suspend fun search(query: SupportSQLiteQuery): List<SettlementEntity>

    /**
     * Atomically replaces all stored settlements for [sourceId] in chunks so
     * large imports stay within SQLite bind-parameter limits and leave prior
     * rows intact on failure.
     */
    @Transaction
    suspend fun replaceBySource(
        sourceId: String,
        settlements: List<SettlementEntity>,
        chunkSize: Int = DEFAULT_REPLACE_CHUNK_SIZE,
    ) {
        deleteBySource(sourceId)
        settlements.chunked(chunkSize).forEach { chunk ->
            upsertAll(chunk)
        }
    }

    companion object {
        const val DEFAULT_REPLACE_CHUNK_SIZE = 500
    }
}
