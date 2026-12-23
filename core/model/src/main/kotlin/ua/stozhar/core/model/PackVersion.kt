package ua.stozhar.core.model

import java.time.Instant

/**
 * A version reported by a [DataSource].
 *
 * [value] is an opaque identity: an ETag, a revision, a catalog date or any
 * other token the source exposes. The project does not assume semantic
 * version ordering across sources, so two versions are considered different
 * whenever their [value] differs.
 */
data class PackVersion(
    val value: String,
    val publishedAt: Instant? = null,
    val sizeBytes: Long? = null,
    val sha256: String? = null,
) {
    init {
        require(value.isNotBlank()) { "Pack version value must not be blank" }
        require(sizeBytes == null || sizeBytes >= 0) { "Pack size must not be negative" }
        require(sha256 == null || SHA256_HEX.matches(sha256)) {
            "SHA-256 checksum must be 64 hexadecimal characters"
        }
    }

    /** True when [other] identifies a different version than this one. */
    fun differsFrom(other: PackVersion): Boolean = value != other.value

    companion object {
        private val SHA256_HEX = Regex("^[0-9a-fA-F]{64}$")
    }
}
