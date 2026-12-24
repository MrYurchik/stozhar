package ua.stozhar.core.zim

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ZimEngineTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createDummyZim(name: String = "test.zim"): java.io.File =
        tempFolder.root.resolve(name).apply { writeBytes(byteArrayOf(1, 2, 3)) }

    private fun fakeInfo(
        path: String,
        hasFulltextIndex: Boolean = true,
    ): ZimArchiveInfo =
        ZimArchiveInfo(
            uuid = "uuid-1",
            path = path,
            fileSizeBytes = 1024L,
            title = "Test ZIM",
            description = "Sample description",
            creator = "Stozhar",
            publisher = "Stozhar",
            date = "2026-10-14",
            name = "test",
            flavour = "mini",
            mainLanguage = "ukr",
            languages = listOf("ukr"),
            articleCount = 2,
            mediaCount = 1,
            entryCount = 3,
            allEntryCount = 4,
            hasFulltextIndex = hasFulltextIndex,
            hasTitleIndex = true,
            hasChecksum = true,
            checksum = "abc123",
            mainEntryPath = "A/Main",
            isMultiPart = false,
        )

    private class FakeArchiveHandle(
        override val info: ZimArchiveInfo,
    ) : ZimArchiveHandle {
        var closed = false
        var closeCount = 0
        var searchCalls = 0
        var suggestCalls = 0
        var integrityResult = true

        private val mainItem =
            ZimItem(
                path = "A/Main",
                title = "Main",
                mimeType = "text/html; charset=utf-8",
                content = "<html><body>Привіт</body></html>".toByteArray(Charsets.UTF_8),
                sizeBytes = 32L,
            )

        override fun readMainEntry(): ZimItem = mainItem

        override fun readByPath(path: String): ZimItem =
            if (path == "A/Main") mainItem else throw ZimEntryNotFoundException("Missing: $path")

        override fun readByTitle(title: String): ZimItem =
            if (title == "Main") mainItem else throw ZimEntryNotFoundException("Missing: $title")

        override fun hasPath(path: String): Boolean = path == "A/Main"

        override fun hasTitle(title: String): Boolean = title == "Main"

        override fun search(
            query: String,
            offset: Int,
            limit: Int,
        ): ZimSearchResult {
            if (!info.hasFulltextIndex) {
                throw ZimSearchUnavailableException("No full-text index")
            }
            searchCalls++
            val hit =
                ZimSearchHit(
                    path = "A/Main",
                    title = "Main",
                    snippet = "<b>Привіт</b> світ",
                    score = 100,
                    wordCount = 2,
                    zimId = info.uuid,
                )
            return ZimSearchResult(
                query = query,
                estimatedMatches = 1L,
                hits = listOf(hit),
                hasMore = false,
            )
        }

        override fun suggest(
            query: String,
            offset: Int,
            limit: Int,
        ): List<ZimSuggestion> {
            suggestCalls++
            return listOf(ZimSuggestion(path = "A/Main", title = "Main", snippet = null))
        }

        override fun verifyIntegrity(): Boolean = integrityResult

        override fun close() {
            closed = true
            closeCount++
        }
    }

    private fun engineWith(handleFactory: (String) -> ZimArchiveHandle): ZimEngine =
        ZimEngine(
            runtime =
                object : ZimRuntime {
                    override fun open(path: String): ZimArchiveHandle = handleFactory(path)
                },
        )

    @Test(expected = ZimOpenException::class)
    fun `open rejects blank path`() {
        runBlocking {
            engineWith { FakeArchiveHandle(fakeInfo(it)) }.open("   ")
        }
    }

    @Test(expected = ZimOpenException::class)
    fun `open rejects missing file`() {
        runBlocking {
            engineWith { FakeArchiveHandle(fakeInfo(it)) }.open(tempFolder.root.resolve("missing.zim"))
        }
    }

    @Test(expected = ZimOpenException::class)
    fun `open rejects directory`() {
        runBlocking {
            engineWith { FakeArchiveHandle(fakeInfo(it)) }.open(tempFolder.root)
        }
    }

    @Test
    fun `open reads main entry path title and metadata`() {
        runBlocking {
            val file = createDummyZim()
            val engine = engineWith { FakeArchiveHandle(fakeInfo(it)) }
            engine.open(file).use { archive ->
                assertEquals("ukr", archive.info.mainLanguage)
                assertTrue(archive.hasPath("A/Main"))
                assertFalse(archive.hasPath("A/Other"))
                assertTrue(archive.hasTitle("Main"))
                val main = archive.readMainEntry()
                assertTrue(main.isHtml)
                assertTrue(main.asUtf8Text().contains("Привіт"))
                assertEquals(main, archive.readByPath("A/Main"))
                assertEquals(main, archive.readByTitle("Main"))
                assertTrue(archive.verifyIntegrity())
            }
        }
    }

    @Test(expected = ZimEntryNotFoundException::class)
    fun `readByPath throws when entry is missing`() {
        runBlocking {
            val engine = engineWith { FakeArchiveHandle(fakeInfo(it)) }
            engine.open(createDummyZim()).use { archive ->
                archive.readByPath("A/Unknown")
            }
        }
    }

    @Test
    fun `search trims query and skips backend on blank query`() {
        runBlocking {
            val handle = FakeArchiveHandle(fakeInfo("test.zim"))
            val engine = engineWith { handle }
            engine.open(createDummyZim()).use { archive ->
                val empty = archive.search("   ")
                assertEquals(0L, empty.estimatedMatches)
                assertTrue(empty.hits.isEmpty())
                assertEquals(0, handle.searchCalls)

                val result = archive.search("  Привіт  ")
                assertEquals("Привіт", result.query)
                assertEquals(1, result.hits.size)
                assertEquals(1, handle.searchCalls)
            }
        }
    }

    @Test(expected = ZimSearchUnavailableException::class)
    fun `search throws when archive lacks fulltext index`() {
        runBlocking {
            val handle = FakeArchiveHandle(fakeInfo("test.zim", hasFulltextIndex = false))
            val engine = engineWith { handle }
            engine.open(createDummyZim()).use { archive ->
                archive.search("query")
            }
        }
    }

    @Test
    fun `suggest trims query and skips backend on blank query`() {
        runBlocking {
            val handle = FakeArchiveHandle(fakeInfo("test.zim"))
            val engine = engineWith { handle }
            engine.open(createDummyZim()).use { archive ->
                assertTrue(archive.suggest("").isEmpty())
                assertEquals(0, handle.suggestCalls)

                val suggestions = archive.suggest(" Main ")
                assertEquals(1, suggestions.size)
                assertEquals("A/Main", suggestions.first().path)
                assertEquals(1, handle.suggestCalls)
            }
        }
    }

    @Test
    fun `probe closes archive and isValidZim catches open errors`() {
        runBlocking {
            val handle = FakeArchiveHandle(fakeInfo("test.zim"))
            val engine = engineWith { handle }
            val info = engine.probe(createDummyZim())
            assertEquals("Test ZIM", info.title)
            assertTrue(handle.closed)
            assertTrue(engine.isValidZim(createDummyZim()))

            val failingEngine =
                engineWith {
                    throw ZimOpenException("corrupt")
                }
            assertFalse(failingEngine.isValidZim(createDummyZim()))
        }
    }

    @Test
    fun `close is idempotent and blocks subsequent operations`() {
        runBlocking {
            val handle = FakeArchiveHandle(fakeInfo("test.zim"))
            val engine = engineWith { handle }
            val archive = engine.open(createDummyZim())
            archive.close()
            archive.close()
            assertTrue(archive.isClosed)
            assertEquals(1, handle.closeCount)

            var threwClosed = false
            try {
                archive.readMainEntry()
            } catch (_: ZimClosedException) {
                threwClosed = true
            }
            assertTrue(threwClosed)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `search rejects negative offset`() {
        runBlocking {
            val engine = engineWith { FakeArchiveHandle(fakeInfo(it)) }
            engine.open(createDummyZim()).use { it.search("test", offset = -1) }
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `search rejects limit above max`() {
        runBlocking {
            val engine = engineWith { FakeArchiveHandle(fakeInfo(it)) }
            engine.open(createDummyZim()).use { it.search("test", limit = ZimArchive.MAX_PAGE_SIZE + 1) }
        }
    }

    @Test
    fun `computeHasMore requires a full page below estimated matches`() {
        assertTrue(computeHasMore(offset = 0, hitCount = 10, limit = 10, estimatedMatches = 25L))
        assertFalse(computeHasMore(offset = 0, hitCount = 9, limit = 10, estimatedMatches = 25L))
        assertFalse(computeHasMore(offset = 10, hitCount = 10, limit = 10, estimatedMatches = 20L))
        assertTrue(computeHasMore(offset = 10, hitCount = 10, limit = 10, estimatedMatches = 21L))
        assertFalse(computeHasMore(offset = 10, hitCount = 3, limit = 10, estimatedMatches = 50L))
    }

    @Test
    fun `zimItem equals hashCode and html detection`() {
        val a = ZimItem("A/1", "Title", "text/html; charset=utf-8", byteArrayOf(1, 2), 2L)
        val b = ZimItem("A/1", "Title", "text/html; charset=utf-8", byteArrayOf(1, 2), 2L)
        val c = ZimItem("A/1", "Title", "image/png", byteArrayOf(1, 2), 2L)
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertTrue(a.isHtml)
        assertFalse(c.isHtml)
    }
}
