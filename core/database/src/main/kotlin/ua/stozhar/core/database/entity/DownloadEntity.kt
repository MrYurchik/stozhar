package ua.stozhar.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import ua.stozhar.core.model.PackState

/**
 * Room representation of a pack download.
 *
 * One row per pack identifies the download that the resumable downloader
 * (`:core:download`) is running, paused or has finished. The row is the
 * durable source of truth across process death: on restart the downloader
 * reads the row and the size of the matching `.part` file to resume with an
 * HTTP `Range` request. The previous installed version on disk is not
 * referenced by this row, so a failed or paused update leaves it intact.
 *
 * [mirrors] stores fallback URLs separated by newlines (URLs cannot contain
 * newlines themselves). [validator] is the raw HTTP validator (a quoted ETag
 * or an RFC 1123 date) sent as `If-Range` when resuming. [errorCode] is a
 * machine-readable failure code (for example `insufficient_space`); the UI
 * layer maps it to a localized message, so no user-facing text is stored.
 */
@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val packId: String,
    val sourceId: String,
    val url: String,
    val mirrors: String,
    val fileName: String,
    val versionValue: String,
    val validator: String? = null,
    val expectedSha256: String? = null,
    val expectedSizeBytes: Long? = null,
    val totalBytes: Long? = null,
    val downloadedBytes: Long = 0L,
    val state: PackState = PackState.QUEUED,
    val errorCode: String? = null,
    val attempts: Int = 0,
    val updatedAt: Long = 0L,
)
