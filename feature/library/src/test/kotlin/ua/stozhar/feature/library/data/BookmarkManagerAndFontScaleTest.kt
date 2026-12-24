package ua.stozhar.feature.library.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkManagerAndFontScaleTest {
    private val first =
        LibraryBookmark(
            archiveId = "/packs/uk.zim",
            archiveTitle = "Wikipedia UK",
            path = "A/Kyiv",
            title = "Kyiv",
            savedAtEpochMs = 100L,
        )
    private val second =
        LibraryBookmark(
            archiveId = "/packs/uk.zim",
            archiveTitle = "Wikipedia UK",
            path = "A/Lviv",
            title = "Lviv",
            savedAtEpochMs = 200L,
        )

    @Test
    fun `toggle adds new bookmark at top and removes existing`() {
        val added = BookmarkManager.toggle(listOf(first), second)
        assertEquals(listOf(second, first), added)
        assertTrue(BookmarkManager.isBookmarked(added, second.archiveId, second.path))

        val removed = BookmarkManager.toggle(added, second)
        assertEquals(listOf(first), removed)
        assertFalse(BookmarkManager.isBookmarked(removed, second.archiveId, second.path))
    }

    @Test
    fun `remove leaves other bookmarks untouched`() {
        val remaining = BookmarkManager.remove(listOf(first, second), first.archiveId, first.path)
        assertEquals(listOf(second), remaining)
    }

    @Test
    fun `font scale clamps to bounds and steps by 25 percent`() {
        assertEquals(LibraryFontScale.MIN_PERCENT, LibraryFontScale.clamp(10))
        assertEquals(LibraryFontScale.MAX_PERCENT, LibraryFontScale.clamp(500))
        assertEquals(100, LibraryFontScale.clamp(102))
        assertEquals(125, LibraryFontScale.increase(100))
        assertEquals(75, LibraryFontScale.decrease(100))
        assertEquals(LibraryFontScale.MAX_PERCENT, LibraryFontScale.increase(LibraryFontScale.MAX_PERCENT))
        assertEquals(LibraryFontScale.MIN_PERCENT, LibraryFontScale.decrease(LibraryFontScale.MIN_PERCENT))
    }
}
