package ua.stozhar.core.download

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ua.stozhar.core.database.dao.DownloadDao
import ua.stozhar.core.database.entity.DownloadEntity
import ua.stozhar.core.model.PackState

/**
 * [DownloadStore] implementation on top of [DownloadDao].
 *
 * Mirrors are stored as a newline-separated list because URLs never contain a
 * newline; every other field maps one-to-one. `totalBytes` is updated with
 * `COALESCE` in the DAO so a response that omits the size never erases a size
 * learned earlier.
 */
class RoomDownloadStore(
    private val dao: DownloadDao,
) : DownloadStore {
    override suspend fun find(packId: String): DownloadRecord? = dao.find(packId)?.toRecord()

    override suspend fun upsert(record: DownloadRecord) {
        dao.upsert(record.toEntity())
    }

    override suspend fun updateState(
        packId: String,
        state: PackState,
        errorCode: String?,
        updatedAt: Long,
    ) {
        dao.updateState(packId, state, errorCode, updatedAt)
    }

    override suspend fun updateProgress(
        packId: String,
        downloadedBytes: Long,
        totalBytes: Long?,
        updatedAt: Long,
    ) {
        dao.updateProgress(packId, downloadedBytes, totalBytes, updatedAt)
    }

    override suspend fun updateAttempts(
        packId: String,
        attempts: Int,
        updatedAt: Long,
    ) {
        dao.updateAttempts(packId, attempts, updatedAt)
    }

    override suspend fun delete(packId: String) {
        dao.delete(packId)
    }

    override fun observe(packId: String): Flow<DownloadRecord?> = dao.observe(packId).map { it?.toRecord() }

    override fun observeAll(): Flow<List<DownloadRecord>> =
        dao.observeAll().map { rows -> rows.map(DownloadEntity::toRecord) }
}

/** Converts a stored `downloads` row into the downloader record. */
fun DownloadEntity.toRecord(): DownloadRecord =
    DownloadRecord(
        packId = packId,
        sourceId = sourceId,
        url = url,
        mirrors = decodeMirrors(mirrors),
        fileName = fileName,
        versionValue = versionValue,
        validator = validator,
        expectedSha256 = expectedSha256,
        expectedSizeBytes = expectedSizeBytes,
        totalBytes = totalBytes ?: expectedSizeBytes,
        downloadedBytes = downloadedBytes,
        state = state,
        errorCode = errorCode,
        attempts = attempts,
        updatedAt = updatedAt,
    )

/** Converts a download record into the storable `downloads` row. */
fun DownloadRecord.toEntity(): DownloadEntity =
    DownloadEntity(
        packId = packId,
        sourceId = sourceId,
        url = url,
        mirrors = encodeMirrors(mirrors),
        fileName = fileName,
        versionValue = versionValue,
        validator = validator,
        expectedSha256 = expectedSha256,
        expectedSizeBytes = expectedSizeBytes,
        totalBytes = totalBytes,
        downloadedBytes = downloadedBytes,
        state = state,
        errorCode = errorCode,
        attempts = attempts,
        updatedAt = updatedAt,
    )

internal fun encodeMirrors(mirrors: List<String>): String = mirrors.joinToString(separator = "\n")

internal fun decodeMirrors(encoded: String): List<String> =
    if (encoded.isBlank()) emptyList() else encoded.split("\n").filter { it.isNotBlank() }
