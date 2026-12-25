package ua.stozhar.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import ua.stozhar.core.database.entity.ShelterEntity
import ua.stozhar.core.database.entity.ShelterSyncStateEntity

/**
 * Read and write access to the `shelters` and `shelter_sync_state` tables (APP-305).
 */
@Dao
@Suppress("TooManyFunctions")
interface ShelterDao {
    @Upsert
    suspend fun upsertAll(shelters: List<ShelterEntity>)

    @Query("SELECT * FROM shelters ORDER BY name, id")
    suspend fun getAll(): List<ShelterEntity>

    @Query("SELECT COUNT(*) FROM shelters")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM shelters WHERE sourceId = :sourceId")
    suspend fun countBySource(sourceId: String): Int

    @Query("DELETE FROM shelters")
    suspend fun deleteAll()

    @Query("DELETE FROM shelters WHERE sourceId = :sourceId")
    suspend fun deleteBySource(sourceId: String)

    /**
     * Atomically replaces all stored shelter rows in a single Room transaction.
     */
    @Transaction
    suspend fun replaceAll(
        shelters: List<ShelterEntity>,
        chunkSize: Int = DEFAULT_REPLACE_CHUNK_SIZE,
    ) {
        deleteAll()
        shelters.chunked(chunkSize).forEach { chunk ->
            upsertAll(chunk)
        }
    }

    /**
     * Returns stored shelters inside the WGS84 bounding box whose kind is one
     * of [kinds] (enum names as stored by `StozharTypeConverters`), ordered by
     * squared degree offset from the given center so [limit] retains the
     * closest candidates.
     */
    @Suppress("LongParameterList")
    @Query(
        "SELECT * FROM shelters WHERE latitude >= :minLatitude AND latitude <= :maxLatitude " +
            "AND longitude >= :minLongitude AND longitude <= :maxLongitude " +
            "AND kind IN (:kinds) " +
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
        kinds: List<String>,
        limit: Int,
    ): List<ShelterEntity>

    @Upsert
    suspend fun upsertSyncState(state: ShelterSyncStateEntity)

    @Query("SELECT * FROM shelter_sync_state WHERE sourceId = :sourceId")
    suspend fun getSyncState(sourceId: String): ShelterSyncStateEntity?

    @Query("SELECT * FROM shelter_sync_state ORDER BY sourceId")
    suspend fun getSyncStates(): List<ShelterSyncStateEntity>

    companion object {
        const val DEFAULT_REPLACE_CHUNK_SIZE: Int = 500
    }
}
