package ua.stozhar.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteQuery
import ua.stozhar.core.database.entity.RagChunkEntity
import ua.stozhar.core.model.GuideDomain

/**
 * Read and write access to `rag_chunks` and its external content FTS5 index.
 *
 * [upsertAll] uses `INSERT ... ON CONFLICT DO UPDATE` semantics so replacing
 * existing chunks fires the FTS5 `AFTER UPDATE` trigger and keeps search fresh.
 */
@Dao
interface RagChunkDao {
    @Upsert
    suspend fun upsertAll(chunks: List<RagChunkEntity>)

    @Query("SELECT * FROM rag_chunks ORDER BY sourceId, ordinal")
    suspend fun getAll(): List<RagChunkEntity>

    @Query("SELECT * FROM rag_chunks WHERE domain = :domain ORDER BY sourceId, ordinal")
    suspend fun getByDomain(domain: GuideDomain): List<RagChunkEntity>

    @Query("SELECT * FROM rag_chunks WHERE sourceId = :sourceId ORDER BY ordinal")
    suspend fun getBySourceId(sourceId: String): List<RagChunkEntity>

    @Query("SELECT COUNT(*) FROM rag_chunks")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM rag_chunks WHERE embedding IS NOT NULL AND embeddingModel = :modelId")
    suspend fun countWithEmbedding(modelId: String): Int

    @Query("DELETE FROM rag_chunks WHERE id NOT IN (:activeIds)")
    suspend fun deleteNotIn(activeIds: List<String>)

    @Query("DELETE FROM rag_chunks")
    suspend fun deleteAll()

    @RawQuery(observedEntities = [RagChunkEntity::class])
    suspend fun searchFts(query: SupportSQLiteQuery): List<RagChunkEntity>
}
