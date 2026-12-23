package ua.stozhar.core.download

import ua.stozhar.core.model.PackState

/**
 * Durable state of one pack download.
 *
 * This is the in-memory mirror of a `downloads` table row. [packId] is the
 * primary key; [state] follows [PackState] and [errorCode] holds a
 * machine-readable failure code from [DownloadFailure.code] (the UI maps it to
 * a Ukrainian string, so no user-facing text is persisted).
 *
 * [totalBytes] is the size learned from the server (`Content-Length` or
 * `Content-Range`), while [expectedSizeBytes] is the size known before the
 * first request from the source metadata.
 */
data class DownloadRecord(
    val packId: String,
    val sourceId: String,
    val url: String,
    val mirrors: List<String> = emptyList(),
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
) {
    init {
        require(packId.isNotBlank()) { "Pack id must not be blank" }
        require(downloadedBytes >= 0) { "Downloaded byte count must not be negative" }
        require(totalBytes == null || totalBytes >= 0) { "Total byte count must not be negative" }
        require(attempts >= 0) { "Attempt count must not be negative" }
    }

    /** Download progress in the `0.0..1.0` range, or `null` while the size is unknown. */
    val progressFraction: Float?
        get() =
            totalBytes?.takeIf { it > 0L }?.let { total ->
                (downloadedBytes.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
            }

    /** Converts the persisted record back into the engine request. */
    fun toSpec(): DownloadSpec =
        DownloadSpec(
            packId = packId,
            sourceId = sourceId,
            url = url,
            mirrors = mirrors,
            fileName = fileName,
            versionValue = versionValue,
            validator = validator,
            expectedSha256 = expectedSha256,
            expectedSizeBytes = expectedSizeBytes,
        )

    companion object {
        /** Creates a queued record for [spec] at [updatedAt] milliseconds. */
        fun fromSpec(
            spec: DownloadSpec,
            state: PackState = PackState.QUEUED,
            updatedAt: Long,
        ): DownloadRecord =
            DownloadRecord(
                packId = spec.packId,
                sourceId = spec.sourceId,
                url = spec.url,
                mirrors = spec.mirrors,
                fileName = spec.fileName,
                versionValue = spec.versionValue,
                validator = spec.validator,
                expectedSha256 = spec.expectedSha256,
                expectedSizeBytes = spec.expectedSizeBytes,
                totalBytes = spec.expectedSizeBytes,
                downloadedBytes = 0L,
                state = state,
                updatedAt = updatedAt,
            )
    }
}
