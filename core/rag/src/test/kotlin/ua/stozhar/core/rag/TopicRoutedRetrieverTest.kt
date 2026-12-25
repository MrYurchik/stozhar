package ua.stozhar.core.rag

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GuideDomain

class TopicRoutedRetrieverTest {
    private class RecordingRagDataSource : RagIndexDataSource {
        var lastDomain: GuideDomain? = null
        var searchCalled = false

        override suspend fun searchFts(
            query: String,
            domain: GuideDomain?,
            limit: Int,
        ): List<RagChunk> {
            searchCalled = true
            lastDomain = domain
            return listOf(
                RagChunk(
                    id = "doc#0",
                    sourceId = "doc",
                    sourceTitle = "Doc",
                    domain = domain ?: GuideDomain.MEDICINE,
                    critical = true,
                    heading = "Heading",
                    headingPath = "Heading",
                    content = "Content",
                    ordinal = 0,
                    sourceUrl = "https://example.org",
                    sourceDate = "2026-01-01",
                    sourceSha256 = "sha",
                    embeddingModel = null,
                    embedding = null,
                ),
            )
        }

        override suspend fun getEmbeddedChunks(
            domain: GuideDomain?,
            modelId: String,
        ): List<RagChunk> = emptyList()
    }

    private class FakeZimSearchSource(
        override val isInstalled: Boolean,
    ) : ZimGeneralSearchSource {
        var lastQuery: String? = null
        var lastLimit: Int = 0
        var callCount = 0

        override suspend fun search(
            query: String,
            limit: Int,
        ): List<ZimGeneralHit> {
            callCount++
            lastQuery = query
            lastLimit = limit
            return if (isInstalled) {
                listOf(
                    ZimGeneralHit(
                        title = "Тарас Шевченко",
                        path = "A/Тарас_Шевченко.html",
                        snippet = "Український поет",
                        score = 95,
                        zimId = "ukwiki",
                    ),
                )
            } else {
                emptyList()
            }
        }
    }

    @Test
    fun generalQueryUsesZimSearchWhenWikipediaInstalled() =
        runBlocking {
            val dataSource = RecordingRagDataSource()
            val zim = FakeZimSearchSource(isInstalled = true)
            val retriever =
                TopicRoutedRetriever(
                    router = TopicRouter(),
                    ragRetriever = HybridRagRetriever(dataSource),
                    zimSearchSource = zim,
                )
            val result = retriever.search("Хто такий Тарас Шевченко?", zimResultLimit = 3)
            assertEquals(GuideDomain.GENERAL, result.decision.domain)
            assertTrue(result.zimAvailable)
            assertTrue(result.usedZimSearch)
            assertEquals(1, zim.callCount)
            assertEquals(3, zim.lastLimit)
            assertEquals("Хто такий Тарас Шевченко?", zim.lastQuery)
            assertEquals("Тарас Шевченко", result.zimHits.first().title)
        }

    @Test
    fun generalQuerySkipsZimWhenWikipediaNotInstalled() =
        runBlocking {
            val dataSource = RecordingRagDataSource()
            val zim = FakeZimSearchSource(isInstalled = false)
            val retriever =
                TopicRoutedRetriever(
                    router = TopicRouter(),
                    ragRetriever = HybridRagRetriever(dataSource),
                    zimSearchSource = zim,
                )
            val result = retriever.search("Яка столиця Франції?")
            assertEquals(GuideDomain.GENERAL, result.decision.domain)
            assertFalse(result.zimAvailable)
            assertFalse(result.usedZimSearch)
            assertEquals(0, zim.callCount)
            assertTrue(result.zimHits.isEmpty())
        }

    @Test
    fun medicineQueryScopesRagAndSkipsZim() =
        runBlocking {
            val dataSource = RecordingRagDataSource()
            val zim = FakeZimSearchSource(isInstalled = true)
            val retriever =
                TopicRoutedRetriever(
                    router = TopicRouter(),
                    ragRetriever = HybridRagRetriever(dataSource),
                    zimSearchSource = zim,
                )
            val result = retriever.search("Як зупинити критичну кровотечу турнікетом?")
            assertEquals(GuideDomain.MEDICINE, result.decision.domain)
            assertEquals(GuideDomain.MEDICINE, dataSource.lastDomain)
            assertFalse(result.usedZimSearch)
            assertEquals(0, zim.callCount)
        }

    @Test
    fun lowConfidenceQuerySearchesAllDomainsWithoutFiltering() =
        runBlocking {
            val dataSource = RecordingRagDataSource()
            val zim = FakeZimSearchSource(isInstalled = true)
            val retriever =
                TopicRoutedRetriever(
                    router = TopicRouter(),
                    ragRetriever = HybridRagRetriever(dataSource),
                    zimSearchSource = zim,
                )
            val result = retriever.search("що робити зараз?")
            assertTrue(result.decision.fallbackToAllDomains)
            assertNull(dataSource.lastDomain)
            assertFalse(result.usedZimSearch)
            assertEquals(0, zim.callCount)
        }
}
