package ua.stozhar.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ua.stozhar.core.database.entity.RadioFrequencyEntity

/**
 * Read and write access to the `radio_frequencies` table (APP-505).
 *
 * Rows are written from the bundled radio directory asset and read back in
 * curator order, so the screen never depends on the network.
 */
@Dao
interface RadioFrequencyDao {
    @Upsert
    suspend fun upsertAll(entries: List<RadioFrequencyEntity>)

    @Query("SELECT * FROM radio_frequencies ORDER BY sortOrder ASC")
    suspend fun getAll(): List<RadioFrequencyEntity>

    @Query("SELECT * FROM radio_frequencies ORDER BY sortOrder ASC")
    fun observeAll(): Flow<List<RadioFrequencyEntity>>

    @Query("SELECT COUNT(*) FROM radio_frequencies")
    suspend fun count(): Int

    @Query("DELETE FROM radio_frequencies WHERE id NOT IN (:activeIds)")
    suspend fun deleteNotIn(activeIds: List<String>)

    @Query("DELETE FROM radio_frequencies")
    suspend fun deleteAll()
}
