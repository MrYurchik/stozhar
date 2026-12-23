package ua.stozhar.core.sources

import ua.stozhar.core.model.PackVersion
import java.io.IOException

/**
 * Current state of a pack as reported by a source adapter.
 *
 * [url] is the resolved download URL. It can differ from the registry URL: the
 * Kiwix adapter returns the newest ZIM snapshot, the Hugging Face adapter
 * returns the pinned revision URL, and the Overpass adapter returns the
 * endpoint that answered. [mirrors] are fallback URLs serving the same bytes.
 */
data class SourceVersion(
    val version: PackVersion,
    val url: String? = null,
    val fileName: String? = null,
    val mirrors: List<String> = emptyList(),
)

/**
 * Thrown when a source cannot be checked: network failure, unexpected HTTP
 * status, malformed payload or missing version information.
 *
 * Extends [IOException] so callers can handle source checks like any other
 * network error while still receiving the offending [sourceId].
 */
class SourceCheckException(
    val sourceId: String,
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

/**
 * Translates one registry entry into the version currently offered by its
 * source.
 *
 * @param installed version currently on disk, if any. Adapters that support
 *   conditional requests may use it to avoid re-downloading metadata and to
 *   return the installed version unchanged when the source reports no update.
 */
interface SourceAdapter<E : SourceEntry> {
    /** Queries the source and returns its current version and size when provided. */
    suspend fun check(
        entry: E,
        installed: PackVersion? = null,
    ): SourceVersion
}
