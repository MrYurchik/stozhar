package ua.stozhar.feature.library.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.zim.ZimEntryNotFoundException
import ua.stozhar.core.zim.ZimOpenException
import ua.stozhar.feature.library.data.LibraryArchive
import ua.stozhar.feature.library.data.LibraryArticle
import ua.stozhar.feature.library.data.LibraryBookmark
import ua.stozhar.feature.library.data.LibraryDataSource
import ua.stozhar.feature.library.data.LibraryFontScale
import ua.stozhar.feature.library.data.LibraryPreferencesStore
import ua.stozhar.feature.library.data.LibraryResource
import ua.stozhar.feature.library.data.LibrarySearchHit
import ua.stozhar.feature.library.data.LibrarySearchOutcome

class LibraryViewModelTest {
    @Test
    fun `external link confirm dismiss and error flow`() {
        val dataSource = FakeLibraryDataSource()
        val viewModel = newViewModel(dataSource)
        viewModel.openArticle(ARCHIVE_ID, FIRST_PATH)

        viewModel.onLinkClicked("https://example.org/help")
        assertEquals("https://example.org/help", viewModel.uiState.value.pendingExternalUrl)
        assertFalse(viewModel.uiState.value.externalLinkError)

        viewModel.dismissExternalLink()
        assertNull(viewModel.uiState.value.pendingExternalUrl)

        viewModel.onLinkClicked("https://example.org/docs")
        val confirmed = viewModel.confirmExternalLink()
        assertEquals("https://example.org/docs", confirmed)
        assertNull(viewModel.uiState.value.pendingExternalUrl)

        viewModel.onExternalLinkOpenFailed()
        assertTrue(viewModel.uiState.value.externalLinkError)

        viewModel.clearExternalLinkError()
        assertFalse(viewModel.uiState.value.externalLinkError)
    }

    @Test
    fun `reader error clears stale article and back restores previous article`() {
        val dataSource =
            FakeLibraryDataSource().apply {
                articleErrors[MISSING_PATH] = ZimEntryNotFoundException("missing")
                articleErrors[OPEN_FAIL_PATH] = ZimOpenException("cannot open")
                articles[NON_HTML_PATH] =
                    LibraryArticle(
                        archiveId = ARCHIVE_ID,
                        archiveTitle = ARCHIVE_TITLE,
                        path = NON_HTML_PATH,
                        title = "Image",
                        mimeType = "image/png",
                        html = "",
                    )
            }
        val viewModel = newViewModel(dataSource)
        viewModel.openArticle(ARCHIVE_ID, FIRST_PATH)

        assertErrorClearsArticleAndBackRestores(viewModel, MISSING_PATH, ReaderErrorKind.NOT_FOUND)
        assertErrorClearsArticleAndBackRestores(viewModel, OPEN_FAIL_PATH, ReaderErrorKind.ARCHIVE_OPEN_FAILED)
        assertErrorClearsArticleAndBackRestores(viewModel, NON_HTML_PATH, ReaderErrorKind.UNSUPPORTED_CONTENT)

        assertTrue(viewModel.navigateReaderBack())
        assertNull(viewModel.uiState.value.readerState)
        assertFalse(viewModel.navigateReaderBack())
    }

    private fun assertErrorClearsArticleAndBackRestores(
        viewModel: LibraryViewModel,
        failingPath: String,
        expectedKind: ReaderErrorKind,
    ) {
        viewModel.openArticle(ARCHIVE_ID, failingPath)
        val errorReader = viewModel.uiState.value.readerState
        assertNull(errorReader?.article)
        assertEquals(expectedKind, errorReader?.errorKind)
        assertFalse(viewModel.uiState.value.isCurrentArticleBookmarked)
        assertEquals(listOf(ARCHIVE_ID to FIRST_PATH), errorReader?.history)

        assertTrue(viewModel.navigateReaderBack())
        val restoredReader = viewModel.uiState.value.readerState
        assertEquals(FIRST_PATH, restoredReader?.article?.path)
        assertNull(restoredReader?.errorKind)
    }

    @Test
    fun `same page fragment link does not reload current article`() {
        val dataSource = FakeLibraryDataSource()
        val viewModel = newViewModel(dataSource)
        viewModel.openArticle(ARCHIVE_ID, FIRST_PATH)
        val readsBefore = dataSource.readArticleCalls

        viewModel.onLinkClicked("Main.html#section-1")
        viewModel.onLinkClicked("https://stozhar.zim/$FIRST_PATH#section-2")
        assertEquals(readsBefore, dataSource.readArticleCalls)
    }

    @Test
    fun `debounced search cancels superseded query`() {
        val dataSource = FakeLibraryDataSource()
        val viewModel = newViewModel(dataSource, searchDebounceMs = 80L)

        viewModel.onSearchQueryChange("first")
        viewModel.onSearchQueryChange("second")

        waitUntil {
            !viewModel.uiState.value.isSearching &&
                viewModel.uiState.value.searchResults
                    .isNotEmpty()
        }

        assertEquals(listOf("second"), dataSource.searchQueries)
        assertEquals(
            "second",
            viewModel.uiState.value.searchResults
                .single()
                .title,
        )
    }

    @Test
    fun `clearing search cancels in-flight search without setting error`() {
        val dataSource = FakeLibraryDataSource(searchDelayMs = 200L)
        val viewModel = newViewModel(dataSource, searchDebounceMs = 0L)

        viewModel.onSearchQueryChange("slow")
        waitUntil { dataSource.searchStartedCount == 1 }
        viewModel.clearSearch()
        waitUntil { dataSource.searchCancelledCount == 1 }

        assertFalse(viewModel.uiState.value.isSearching)
        assertFalse(viewModel.uiState.value.searchError)
        assertTrue(
            viewModel.uiState.value.searchResults
                .isEmpty(),
        )
    }

    private fun newViewModel(
        dataSource: FakeLibraryDataSource,
        searchDebounceMs: Long = 0L,
    ): LibraryViewModel =
        LibraryViewModel(
            dataSource = dataSource,
            preferencesStore = InMemoryLibraryPreferencesStore(),
            searchDebounceMs = searchDebounceMs,
            coroutineContext = Dispatchers.Unconfined,
        )

    private fun waitUntil(
        timeoutMs: Long = 2_000L,
        predicate: () -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            Thread.sleep(10L)
        }
        assertTrue("Condition not met within ${timeoutMs}ms", predicate())
    }

    private class InMemoryLibraryPreferencesStore : LibraryPreferencesStore {
        private var bookmarks: List<LibraryBookmark> = emptyList()
        private var fontScale: Int = LibraryFontScale.DEFAULT_PERCENT

        override fun loadBookmarks(): List<LibraryBookmark> = bookmarks

        override fun saveBookmarks(bookmarks: List<LibraryBookmark>) {
            this.bookmarks = bookmarks
        }

        override fun loadFontScalePercent(): Int = fontScale

        override fun saveFontScalePercent(percent: Int) {
            this.fontScale = percent
        }
    }

    private class FakeLibraryDataSource(
        private val searchDelayMs: Long = 0L,
    ) : LibraryDataSource {
        val articles =
            mutableMapOf(
                FIRST_PATH to
                    LibraryArticle(
                        archiveId = ARCHIVE_ID,
                        archiveTitle = ARCHIVE_TITLE,
                        path = FIRST_PATH,
                        title = "Main",
                        mimeType = "text/html; charset=utf-8",
                        html = "<html><body>Hello</body></html>",
                    ),
            )
        val articleErrors = mutableMapOf<String, Throwable>()
        val searchQueries = mutableListOf<String>()
        var readArticleCalls = 0

        @Volatile var searchStartedCount = 0

        @Volatile var searchCancelledCount = 0

        override suspend fun listArchives(): List<LibraryArchive> =
            listOf(
                LibraryArchive(
                    id = ARCHIVE_ID,
                    filePath = "/tmp/test.zim",
                    fileName = "test.zim",
                    title = ARCHIVE_TITLE,
                    description = null,
                    language = "uk",
                    articleCount = 1,
                    fileSizeBytes = 1024L,
                    hasFulltextIndex = true,
                    date = "2026-01-01",
                    mainEntryPath = FIRST_PATH,
                ),
            )

        override suspend fun openMainEntry(archiveId: String): LibraryArticle = readArticle(archiveId, FIRST_PATH)

        override suspend fun readArticle(
            archiveId: String,
            path: String,
        ): LibraryArticle {
            readArticleCalls += 1
            articleErrors[path]?.let { throw it }
            return articles[path] ?: throw ZimEntryNotFoundException("Not found: $path")
        }

        override suspend fun readResource(
            archiveId: String,
            path: String,
        ): LibraryResource? = null

        override suspend fun search(
            query: String,
            archiveId: String?,
            limit: Int,
        ): LibrarySearchOutcome {
            searchStartedCount += 1
            try {
                if (searchDelayMs > 0L) delay(searchDelayMs)
            } catch (error: CancellationException) {
                searchCancelledCount += 1
                throw error
            }
            searchQueries.add(query)
            return LibrarySearchOutcome(
                hits =
                    listOf(
                        LibrarySearchHit(
                            archiveId = ARCHIVE_ID,
                            archiveTitle = ARCHIVE_TITLE,
                            path = FIRST_PATH,
                            title = query,
                            snippet = "snippet",
                        ),
                    ),
                unavailableArchiveTitles = emptyList(),
            )
        }

        override suspend fun suggest(
            query: String,
            archiveId: String?,
            limit: Int,
        ): List<LibrarySearchHit> = emptyList()

        override fun close() = Unit
    }

    companion object {
        private const val ARCHIVE_ID = "/tmp/test.zim"
        private const val ARCHIVE_TITLE = "Test Archive"
        private const val FIRST_PATH = "A/Main.html"
        private const val MISSING_PATH = "A/Missing.html"
        private const val OPEN_FAIL_PATH = "A/OpenFail.html"
        private const val NON_HTML_PATH = "A/NonHtml.png"
    }
}
