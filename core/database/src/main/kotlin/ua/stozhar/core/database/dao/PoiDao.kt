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
@Suppress("TooManyFunctions")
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

    @Query("SELECT COUNT(*) FROM pois WHERE sourceId = :sourceId")
    suspend fun countBySource(sourceId: String): Int

    @Query("DELETE FROM pois")
    suspend fun deleteAll()

    @Query("DELETE FROM pois WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM pois WHERE sourceId = :sourceId")
    suspend fun deleteBySource(sourceId: String)

    /**
     * Returns stored POIs inside the WGS84 bounding box whose category is one
     * of [categories] (enum names as stored by `StozharTypeConverters`).
     *
     * Rows are ordered by squared degree offset from the given center, which
     * keeps the closest candidates when [limit] truncates the result; callers
     * compute the exact geodesic distance afterwards with
     * [ua.stozhar.core.database.search.NearestPoiSearch].
     */
    @Suppress("LongParameterList")
    @Query(
        "SELECT * FROM pois WHERE latitude >= :minLatitude AND latitude <= :maxLatitude " +
            "AND longitude >= :minLongitude AND longitude <= :maxLongitude " +
            "AND category IN (:categories) " +
            "ORDER BY (latitude - :centerLatitude) * (latitude - :centerLatitude) + " +
            "(longitude - :centerLongitude) * (longitude - :centerLongitude), id " +
            "LIMIT :limit",
    )
    suspend fun findInBounds(
        minLatitude: Double,
        maxLatitude: Double,
        minLongitude: Double,
        maxLongitude: Double,
        centerLatitude: Double,
        centerLongitude: Double,
        categories: List<String>,
        limit: Int,
    ): List<PoiEntity>

    @RawQuery(observedEntities = [PoiEntity::class])
    suspend fun search(query: SupportSQLiteQuery): List<PoiEntity>

    @RawQuery(observedEntities = [PoiEntity::class])
    fun observeSearch(query: SupportSQLiteQuery): Flow<List<PoiEntity>>
}
