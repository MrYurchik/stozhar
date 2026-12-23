package ua.stozhar.core.download

import kotlinx.coroutines.flow.Flow
import ua.stozhar.core.model.PackState

/**
 * Durable storage of download records, backed by the `downloads` table.
 *
 * The engine and the WorkManager runner depend on this interface instead of
 * Room, so state transitions and resume-after-process-kill can be tested on
 * the JVM with an in-memory store.
 */
interface DownloadStore {
    /** Returns the stored record for [packId], or `null` when no download exists. */
    suspend fun find(packId: String): DownloadRecord?

    /** Inserts or replaces the record of [record]'s pack. */
    suspend fun upsert(record: DownloadRecord)

    /** Persists a state transition without touching the byte counters. */
    suspend fun updateState(
        packId: String,
        state: PackState,
        errorCode: String?,
        updatedAt: Long,
    )

    /** Persists a progress checkpoint without changing the state. */
    suspend fun updateProgress(
        packId: String,
        downloadedBytes: Long,
        totalBytes: Long?,
        updatedAt: Long,
    )

    /** Persists the number of attempts made for the download. */
    suspend fun updateAttempts(
        packId: String,
        attempts: Int,
        updatedAt: Long,
    )

    /** Removes the record of [packId]. */
    suspend fun delete(packId: String)

    /** Observes one pack's record; emits `null` when the record is removed. */
    fun observe(packId: String): Flow<DownloadRecord?>

    /** Observes every stored download, newest first. */
    fun observeAll(): Flow<List<DownloadRecord>>
}
