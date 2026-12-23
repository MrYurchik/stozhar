package ua.stozhar.core.download

/**
 * Machine-readable failure of a download.
 *
 * [code] is stored in the `downloads` row and mapped by the UI to a localized
 * message. [retryable] tells the WorkManager layer whether scheduling another
 * run can reasonably help (`Result.retry()`) or the failure is final until
 * the user acts (`Result.failure()`), for example when free space is missing.
 */
sealed class DownloadFailure(
    val code: String,
    val retryable: Boolean,
) {
    /** The volume cannot hold the remaining bytes plus the safety headroom. */
    data class InsufficientSpace(
        val requiredBytes: Long,
        val availableBytes: Long,
    ) : DownloadFailure(CODE_INSUFFICIENT_SPACE, retryable = false)

    /** No usable network, or a metered network while Wi-Fi-only is on. */
    data class NetworkUnavailable(
        val reason: NetworkBlockReason,
    ) : DownloadFailure(reason.code, retryable = true)

    /** The server answered with a non-success status. */
    data class HttpStatus(
        val statusCode: Int,
        val url: String,
    ) : DownloadFailure(Companion.httpCode(statusCode), retryable = isRetryableHttpStatus(statusCode))

    /** The downloaded file failed SHA-256, size or open verification. */
    data class Integrity(
        val failure: IntegrityFailure,
    ) : DownloadFailure(CODE_INTEGRITY, retryable = true)

    /** Network or file-system I/O error; the `.part` file is kept for resume. */
    data class Io(
        val detail: String?,
    ) : DownloadFailure(CODE_IO, retryable = true)

    /** The storage directory or the staging file could not be created. */
    data class Storage(
        val detail: String,
    ) : DownloadFailure(CODE_STORAGE, retryable = false)

    companion object {
        const val CODE_INSUFFICIENT_SPACE = "insufficient_space"
        const val CODE_INTEGRITY = "integrity_failed"
        const val CODE_IO = "io_error"
        const val CODE_STORAGE = "storage_error"

        private const val HTTP_REQUEST_TIMEOUT = 408
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val HTTP_SERVER_ERROR_MIN = 500

        /** Builds the stable error code for an HTTP status. */
        fun httpCode(statusCode: Int): String = "http_$statusCode"

        /** Whether a status is transient and worth retrying. */
        fun isRetryableHttpStatus(statusCode: Int): Boolean =
            statusCode == HTTP_REQUEST_TIMEOUT ||
                statusCode == HTTP_TOO_MANY_REQUESTS ||
                statusCode >= HTTP_SERVER_ERROR_MIN
    }
}

/** Outcome of one [DownloadEngine.execute] call. */
sealed interface DownloadResult {
    /**
     * The file passed verification and was atomically moved into place.
     * [sha256] is the verified digest when a checksum was known, otherwise
     * `null`.
     */
    data class Completed(
        val targetPath: String,
        val bytes: Long,
        val sha256: String?,
    ) : DownloadResult

    /**
     * The download stopped on a pause request or coroutine cancellation. The
     * `.part` file keeps every byte received so far and the next run resumes
     * with an HTTP `Range` request.
     */
    data class Paused(
        val downloadedBytes: Long,
        val totalBytes: Long?,
    ) : DownloadResult

    /**
     * The download failed. [downloadedBytes] is the size of the retained
     * `.part` file (if any) and [failure] explains why. Any previously
     * installed version on disk is untouched.
     */
    data class Failed(
        val failure: DownloadFailure,
        val downloadedBytes: Long,
        val totalBytes: Long?,
    ) : DownloadResult
}
