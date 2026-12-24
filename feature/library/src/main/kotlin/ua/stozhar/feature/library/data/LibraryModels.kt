package ua.stozhar.feature.library.data

/** Top-level tab inside the offline Library screen. */
enum class LibraryTab {
    ARCHIVES,
    BOOKMARKS,
}

/** Metadata describing one local ZIM archive available on device storage. */
data class LibraryArchive(
    val id: String,
    val filePath: String,
    val fileName: String,
    val title: String,
    val description: String?,
    val language: String?,
    val articleCount: Int,
    val fileSizeBytes: Long,
    val hasFulltextIndex: Boolean,
    val date: String?,
    val mainEntryPath: String?,
)

/** HTML article loaded from a local ZIM archive. */
data class LibraryArticle(
    val archiveId: String,
    val archiveTitle: String,
    val path: String,
    val title: String,
    val mimeType: String,
    val html: String,
)

/** Raw embedded resource (CSS, image, SVG, font) served to the offline reader. */
data class LibraryResource(
    val mimeType: String,
    val content: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LibraryResource) return false
        return mimeType == other.mimeType && content.contentEquals(other.content)
    }

    override fun hashCode(): Int = HASH_MULTIPLIER * mimeType.hashCode() + content.contentHashCode()

    private companion object {
        const val HASH_MULTIPLIER = 31
    }
}

/** One search hit or title suggestion returned across local ZIM archives. */
data class LibrarySearchHit(
    val archiveId: String,
    val archiveTitle: String,
    val path: String,
    val title: String,
    val snippet: String,
)

/** Combined search result across one or more local ZIM archives. */
data class LibrarySearchOutcome(
    val hits: List<LibrarySearchHit>,
    val unavailableArchiveTitles: List<String>,
)

/** User-saved bookmark pointing to a specific article inside a ZIM archive. */
data class LibraryBookmark(
    val archiveId: String,
    val archiveTitle: String,
    val path: String,
    val title: String,
    val savedAtEpochMs: Long,
)

/** Font size bounds and step for the offline article reader. */
object LibraryFontScale {
    const val MIN_PERCENT = 75
    const val MAX_PERCENT = 200
    const val DEFAULT_PERCENT = 100
    const val STEP_PERCENT = 25

    fun clamp(percent: Int): Int {
        val bounded = percent.coerceIn(MIN_PERCENT, MAX_PERCENT)
        val steps = ((bounded - MIN_PERCENT) + (STEP_PERCENT / 2)) / STEP_PERCENT
        return MIN_PERCENT + (steps * STEP_PERCENT)
    }

    fun increase(current: Int): Int = clamp(current + STEP_PERCENT)

    fun decrease(current: Int): Int = clamp(current - STEP_PERCENT)
}
