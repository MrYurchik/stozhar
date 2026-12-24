package ua.stozhar.feature.library.data

import org.junit.Assert.assertEquals
import org.junit.Test
import ua.stozhar.core.zim.ZimSuggestion

class LibraryRepositorySuggestionTest {
    @Test
    fun `suggestion snippets strip libzim bold highlight markup`() {
        val snippet = "<b>Python</b></span><span data-suggestion-path=\"/A/x\">/<b>Python</b></span>"

        val hit =
            mapSuggestionToHit(
                archive = archive,
                suggestion =
                    ZimSuggestion(
                        path = "A/Python.html",
                        title = "Python/Оптимізація коду",
                        snippet = "<b>Python</b>/Оптимізація коду",
                    ),
            )

        assertEquals("Python/Оптимізація коду", hit.snippet)
        assertEquals("Python/Оптимізація коду", hit.title)
        assertEquals("A/Python.html", hit.path)
        assertEquals(ARCHIVE_ID, hit.archiveId)
        assertEquals(ARCHIVE_TITLE, hit.archiveTitle)

        val nested =
            mapSuggestionToHit(
                archive = archive,
                suggestion = ZimSuggestion(path = "A/Nested.html", title = "Nested", snippet = snippet),
            )
        assertEquals("Python/Python", nested.snippet)
    }

    @Test
    fun `suggestion without snippet or title falls back safely`() {
        val hit =
            mapSuggestionToHit(
                archive = archive,
                suggestion = ZimSuggestion(path = "A/Bare.html", title = "  ", snippet = null),
            )

        assertEquals("", hit.snippet)
        assertEquals("A/Bare.html", hit.title)
    }

    private companion object {
        const val ARCHIVE_ID = "/tmp/test.zim"
        const val ARCHIVE_TITLE = "Test Archive"

        val archive =
            LibraryArchive(
                id = ARCHIVE_ID,
                filePath = ARCHIVE_ID,
                fileName = "test.zim",
                title = ARCHIVE_TITLE,
                description = null,
                language = "uk",
                articleCount = 1,
                fileSizeBytes = 1024L,
                hasFulltextIndex = true,
                date = "2026-01-01",
                mainEntryPath = "A/Main.html",
            )
    }
}
