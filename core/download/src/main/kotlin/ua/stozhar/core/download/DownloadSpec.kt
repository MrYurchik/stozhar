package ua.stozhar.core.download

import ua.stozhar.core.model.PackVersion

/**
 * Immutable description of one resumable file download.
 *
 * A spec is derived from a version reported by `:core:sources` and stays
 * stable for the whole download: [url] and [mirrors] serve the bytes of
 * [versionValue]. [validator] is the raw HTTP validator of that version (a
 * quoted `ETag` or an RFC 1123 date) and is sent as `If-Range` on resume so a
 * changed resource restarts from byte zero instead of appending mismatched
 * bytes.
 *
 * [expectedSha256] is used for integrity verification when the source
 * publishes a checksum (Hugging Face LFS, Kiwix `.sha256` sidecar). When it is
 * absent the verifier falls back to the expected size and a test opening of
 * the file.
 *
 * The constructor validates every field that later becomes a file or
 * request path, so a malicious or malformed pack id or file name cannot escape
 * the pack storage directory.
 */
data class DownloadSpec(
    val packId: String,
    val sourceId: String,
    val url: String,
    val mirrors: List<String> = emptyList(),
    val fileName: String,
    val versionValue: String,
    val validator: String? = null,
    val expectedSha256: String? = null,
    val expectedSizeBytes: Long? = null,
) {
    init {
        require(PACK_ID_PATTERN.matches(packId)) {
            "Pack id must be a safe directory name: '$packId'"
        }
        require(sourceId.isNotBlank()) { "Source id must not be blank" }
        require(isHttpUrl(url)) { "Download URL must be http(s): '$url'" }
        require(mirrors.all(::isHttpUrl)) { "Every mirror must be an http(s) URL" }
        require(isSafeFileName(fileName)) { "File name must be a plain file name: '$fileName'" }
        require(versionValue.isNotBlank()) { "Version value must not be blank" }
        require(validator == null || validator.isNotBlank()) { "Validator must not be blank when present" }
        require(expectedSha256 == null || SHA256_PATTERN.matches(expectedSha256)) {
            "Expected SHA-256 must be 64 hexadecimal characters"
        }
        require(expectedSizeBytes == null || expectedSizeBytes >= 0) {
            "Expected size must not be negative"
        }
    }

    /** Primary URL followed by the mirrors, without duplicates, in try order. */
    val candidateUrls: List<String>
        get() = (listOf(url) + mirrors).distinct()

    /** Whether a SHA-256 checksum is known for this download. */
    val hasChecksum: Boolean
        get() = expectedSha256 != null

    companion object {
        private val PACK_ID_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]*$")
        private val SHA256_PATTERN = Regex("^[0-9a-fA-F]{64}$")

        internal fun isHttpUrl(value: String): Boolean = value.startsWith("http://") || value.startsWith("https://")

        internal fun isSafeFileName(value: String): Boolean =
            value.isNotBlank() &&
                value != "." &&
                value != ".." &&
                value.indexOf('/') < 0 &&
                value.indexOf('\\') < 0 &&
                value.indexOf('\u0000') < 0

        /**
         * Builds a spec from a version reported by `:core:sources`.
         *
         * [PackVersion.sizeBytes] becomes the expected size and
         * [PackVersion.sha256] the expected checksum when the source provides
         * them. Callers add [mirrors] and the `If-Range` [validator] with
         * `copy(...)` when the source reports them separately.
         */
        fun fromVersion(
            packId: String,
            sourceId: String,
            url: String,
            fileName: String,
            version: PackVersion,
        ): DownloadSpec =
            DownloadSpec(
                packId = packId,
                sourceId = sourceId,
                url = url,
                fileName = fileName,
                versionValue = version.value,
                expectedSha256 = version.sha256,
                expectedSizeBytes = version.sizeBytes,
            )
    }
}
