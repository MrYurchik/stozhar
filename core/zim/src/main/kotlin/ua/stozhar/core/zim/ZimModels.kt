package ua.stozhar.core.zim

/**
 * Metadata snapshot describing an opened ZIM archive.
 *
 * Metadata fields come verbatim from the ZIM header/metadata entries and are
 * `null` when absent in the file.
 */
data class ZimArchiveInfo(
    val uuid: String,
    val path: String,
    val fileSizeBytes: Long,
    val title: String?,
    val description: String?,
    val creator: String?,
    val publisher: String?,
    val date: String?,
    val name: String?,
    val flavour: String?,
    val mainLanguage: String?,
    val languages: List<String>,
    val articleCount: Int,
    val mediaCount: Int,
    val entryCount: Int,
    val allEntryCount: Int,
    val hasFulltextIndex: Boolean,
    val hasTitleIndex: Boolean,
    val hasChecksum: Boolean,
    val checksum: String?,
    val mainEntryPath: String?,
    val isMultiPart: Boolean,
)

/**
 * Content item read from a ZIM archive (HTML article, image, stylesheet,
 * script or other embedded resource).
 */
data class ZimItem(
    val path: String,
    val title: String,
    val mimeType: String,
    val content: ByteArray,
    val sizeBytes: Long,
) {
    /** True when the item's MIME type represents HTML content. */
    val isHtml: Boolean
        get() = mimeType.substringBefore(';').trim().equals(HTML_MIME_TYPE, ignoreCase = true)

    /** Decodes [content] as UTF-8 text. */
    fun asUtf8Text(): String = String(content, Charsets.UTF_8)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ZimItem) return false
        return path == other.path &&
            title == other.title &&
            mimeType == other.mimeType &&
            sizeBytes == other.sizeBytes &&
            content.contentEquals(other.content)
    }

    override fun hashCode(): Int {
        var result = path.hashCode()
        result = HASH_MULTIPLIER * result + title.hashCode()
        result = HASH_MULTIPLIER * result + mimeType.hashCode()
        result = HASH_MULTIPLIER * result + sizeBytes.hashCode()
        result = HASH_MULTIPLIER * result + content.contentHashCode()
        return result
    }

    private companion object {
        const val HTML_MIME_TYPE = "text/html"
        const val HASH_MULTIPLIER = 31
    }
}

/** One match returned by a ZIM full-text index search. */
data class ZimSearchHit(
    val path: String,
    val title: String,
    val snippet: String,
    val score: Int,
    val wordCount: Int,
    val zimId: String,
)

/** One page of results returned by [ZimArchive.search]. */
data class ZimSearchResult(
    val query: String,
    val estimatedMatches: Long,
    val hits: List<ZimSearchHit>,
    val hasMore: Boolean,
)

/** One title-based autocomplete suggestion returned by [ZimArchive.suggest]. */
data class ZimSuggestion(
    val path: String,
    val title: String,
    val snippet: String?,
)

/** Base exception for ZIM archive operations. */
sealed class ZimException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

/** Thrown when a ZIM file is missing, unreadable or fails libzim format validation. */
class ZimOpenException(
    message: String,
    cause: Throwable? = null,
) : ZimException(message, cause)

/** Thrown when a requested entry path, title or main entry does not exist. */
class ZimEntryNotFoundException(
    message: String,
    cause: Throwable? = null,
) : ZimException(message, cause)

/** Thrown when full-text search is requested on an archive without a full-text index. */
class ZimSearchUnavailableException(
    message: String,
    cause: Throwable? = null,
) : ZimException(message, cause)

/** Thrown when an operation is attempted on a closed [ZimArchive]. */
class ZimClosedException(
    message: String = "ZIM archive is closed",
) : ZimException(message)
