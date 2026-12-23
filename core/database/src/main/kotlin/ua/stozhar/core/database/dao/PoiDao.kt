package ua.stozhar.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow
import ua.stozhar.core.database.entity.PoiEntity

/**
 * Read and write access to the `pois` table.
 *
 * [upsert] uses `INSERT ... ON CONFLICT DO UPDATE` semantics, so replacing an
 * existing row fires the FTS5 `AFTER UPDATE` trigger and keeps the search
 * index free of stale entries. Search methods are raw queries because Room
 * cannot validate FTS5 virtual tables at compile time; build the query with
 * [ua.stozhar.core.database.search.PoiSearch].
 */
@Dao
interface PoiDao {
    @Upsert
    suspend fun upsert(poi: PoiEntity)

    @Upsert
    suspend fun upsertAll(pois: List<PoiEntity>)

    @Query("SELECT * FROM pois WHERE id = :id")
    suspend fun findById(id: String): PoiEntity?

    @Query("SELECT * FROM pois ORDER BY name, id")
    suspend fun getAll(): List<PoiEntity>

    @Query("SELECT COUNT(*) FROM pois")
    suspend fun count(): Int

    @Query("DELETE FROM pois")
    suspend fun deleteAll()

    @Query("DELETE FROM pois WHERE id = :id")
    suspend fun deleteById(id: String)

    @RawQuery(observedEntities = [PoiEntity::class])
    suspend fun search(query: SupportSQLiteQuery): List<PoiEntity>

    @RawQuery(observedEntities = [PoiEntity::class])
    fun observeSearch(query: SupportSQLiteQuery): Flow<List<PoiEntity>>
}
