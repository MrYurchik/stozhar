package ua.stozhar.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow
import ua.stozhar.core.database.entity.GuideEntity
import ua.stozhar.core.model.GuideDomain

/**
 * Read and write access to the `guides` table and its FTS5 index.
 *
 * [upsertAll] uses `INSERT ... ON CONFLICT DO UPDATE` semantics so replacing
 * existing rows fires the FTS5 `AFTER UPDATE` trigger and keeps search fresh.
 */
@Dao
interface GuideDao {
    @Upsert
    suspend fun upsertAll(guides: List<GuideEntity>)

    @Query("SELECT * FROM guides ORDER BY critical DESC, title, id")
    suspend fun getAll(): List<GuideEntity>

    @Query("SELECT * FROM guides ORDER BY critical DESC, title, id")
    fun observeAll(): Flow<List<GuideEntity>>

    @Query("SELECT * FROM guides WHERE domain = :domain ORDER BY critical DESC, title, id")
    fun observeByDomain(domain: GuideDomain): Flow<List<GuideEntity>>

    @Query("SELECT * FROM guides WHERE id = :id")
    suspend fun findById(id: String): GuideEntity?

    @Query("SELECT COUNT(*) FROM guides")
    suspend fun count(): Int

    @Query("DELETE FROM guides WHERE id NOT IN (:activeIds)")
    suspend fun deleteNotIn(activeIds: List<String>)

    @Query("DELETE FROM guides")
    suspend fun deleteAll()

    @RawQuery(observedEntities = [GuideEntity::class])
    suspend fun search(query: SupportSQLiteQuery): List<GuideEntity>

    @RawQuery(observedEntities = [GuideEntity::class])
    fun observeSearch(query: SupportSQLiteQuery): Flow<List<GuideEntity>>
}
