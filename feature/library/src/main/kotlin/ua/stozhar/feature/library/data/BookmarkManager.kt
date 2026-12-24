package ua.stozhar.feature.library.data

/**
 * Pure bookmark list operations shared by the ViewModel and unit tests.
 */
object BookmarkManager {
    /** Returns true when an article in [archiveId] at [path] is bookmarked. */
    fun isBookmarked(
        bookmarks: List<LibraryBookmark>,
        archiveId: String,
        path: String,
    ): Boolean = bookmarks.any { it.archiveId == archiveId && it.path == path }

    /**
     * Toggles [candidate] in [bookmarks]: removes it if already present, or
     * inserts it at the top of the list when absent.
     */
    fun toggle(
        bookmarks: List<LibraryBookmark>,
        candidate: LibraryBookmark,
    ): List<LibraryBookmark> {
        val exists = isBookmarked(bookmarks, candidate.archiveId, candidate.path)
        return if (exists) {
            remove(bookmarks, candidate.archiveId, candidate.path)
        } else {
            listOf(candidate) + bookmarks
        }
    }

    /** Removes the bookmark matching [archiveId] and [path], preserving order. */
    fun remove(
        bookmarks: List<LibraryBookmark>,
        archiveId: String,
        path: String,
    ): List<LibraryBookmark> = bookmarks.filterNot { it.archiveId == archiveId && it.path == path }
}
