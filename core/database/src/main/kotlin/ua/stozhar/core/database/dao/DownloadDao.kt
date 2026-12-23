package ua.stozhar.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ua.stozhar.core.database.entity.DownloadEntity
import ua.stozhar.core.model.PackState

/**
 * Read and write access to the `downloads` table.
 *
 * The update queries are targeted instead of read-modify-write so the
 * download worker can persist frequent progress checkpoints without keeping a
 * stale copy of the row in memory, and the UI can observe the same row at the
 * same time. State transitions and byte counters are separate updates because
 * a transition always follows a progress checkpoint in the same worker step.
 */
@Dao
interface DownloadDao {
    @Upsert
    suspend fun upsert(download: DownloadEntity)

    @Query("SELECT * FROM downloads WHERE packId = :packId")
    suspend fun find(packId: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE packId = :packId")
    fun observe(packId: String): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads ORDER BY updatedAt DESC, packId")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads ORDER BY updatedAt DESC, packId")
    suspend fun getAll(): List<DownloadEntity>

    @Query("UPDATE downloads SET state = :state, errorCode = :errorCode, updatedAt = :updatedAt WHERE packId = :packId")
    suspend fun updateState(
        packId: String,
        state: PackState,
        errorCode: String?,
        updatedAt: Long,
    )

    @Query(
        "UPDATE downloads SET downloadedBytes = :downloadedBytes, " +
            "totalBytes = COALESCE(:totalBytes, totalBytes), " +
            "updatedAt = :updatedAt WHERE packId = :packId",
    )
    suspend fun updateProgress(
        packId: String,
        downloadedBytes: Long,
        totalBytes: Long?,
        updatedAt: Long,
    )

    @Query("UPDATE downloads SET attempts = :attempts, updatedAt = :updatedAt WHERE packId = :packId")
    suspend fun updateAttempts(
        packId: String,
        attempts: Int,
        updatedAt: Long,
    )

    @Query("DELETE FROM downloads WHERE packId = :packId")
    suspend fun delete(packId: String)
}
