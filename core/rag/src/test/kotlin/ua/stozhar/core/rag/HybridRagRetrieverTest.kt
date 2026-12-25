package ua.stozhar.core.rag

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GuideDomain
import java.io.File

class HybridRagRetrieverTest {
    private val medChunk =
        chunk("first-aid#0", "first-aid", GuideDomain.MEDICINE, floatArrayOf(1f, 0f, 0f))
    private val survivalChunk =
        chunk("water#0", "water", GuideDomain.SURVIVAL, floatArrayOf(0f, 1f, 0f))
    private val safetyChunk =
        chunk("mine#0", "mine", GuideDomain.SAFETY, floatArrayOf(0f, 0f, 1f))

    private val fakeDataSource =
        object : RagIndexDataSource {
            override suspend fun searchFts(
                query: String,
                domain: GuideDomain?,
                limit: Int,
            ): List<RagChunk> {
                val base = listOf(safetyChunk, survivalChunk, medChunk)
                return base.filter { domain == null || it.domain == domain }.take(limit)
            }

            override suspend fun getEmbeddedChunks(
                domain: GuideDomain?,
                modelId: String,
            ): List<RagChunk> =
                listOf(medChunk, survivalChunk, safetyChunk)
                    .filter { domain == null || it.domain == domain }
                    .filter { it.embeddingModel == modelId && it.embedding != null }
        }

    @Test
    fun fallsBackToFts5WhenEmbeddingsPackIsAbsent() =
        runBlocking {
            val retriever = HybridRagRetriever(fakeDataSource, UnavailableQueryEmbedder)
            val result = retriever.search("кровотеча", topK = 3)
            assertEquals(RetrievalMode.FTS5_ONLY, result.mode)
            assertEquals(
                "mine#0",
                result.hits
                    .first()
                    .chunk.id,
            )
            assertEquals(3, result.hits.size)
        }

    @Test
    fun hybridFusionCombinesFts5AndVectorRankings() =
        runBlocking {
            val embedder =
                object : QueryEmbedder {
                    override val modelId = EmbeddingVector.DEFAULT_MODEL_ID
                    override val dimension = 3
                    override val isAvailable = true

                    override suspend fun embedQuery(query: String): FloatArray = floatArrayOf(0.99f, 0.05f, 0f)
                }
            val retriever = HybridRagRetriever(fakeDataSource, embedder)
            val result = retriever.search("турнікет", topK = 3)
            assertEquals(RetrievalMode.HYBRID, result.mode)
            assertEquals(3, result.hits.size)
            assertTrue(result.hits.all { it.ftsRank != null && it.vectorRank != null })
            // Vector similarity should lift the matching chunk into the top results.
            assertEquals(
                "first-aid#0",
                result.hits
                    .first { it.vectorRank == 1 }
                    .chunk.id,
            )
        }

    @Test
    fun respectsDomainFilterInBothModes() =
        runBlocking {
            val retriever = HybridRagRetriever(fakeDataSource, UnavailableQueryEmbedder)
            val result = retriever.search("запит", domain = GuideDomain.MEDICINE, topK = 5)
            assertEquals(listOf("first-aid#0"), result.hits.map { it.chunk.id })
        }

    @Test
    fun embeddingsPackLocatorRequiresNonEmptyModelAndTokenizer() {
        val tmpDir =
            kotlin.io.path
                .createTempDirectory("stozhar-rag-")
                .toFile()
        try {
            assertFalse(EmbeddingsPackLocator.isPackInstalled(tmpDir))
            File(tmpDir, EmbeddingsPackLocator.MODEL_FILE_NAME).writeBytes(byteArrayOf(1))
            assertFalse(EmbeddingsPackLocator.isPackInstalled(tmpDir))
            File(tmpDir, EmbeddingsPackLocator.TOKENIZER_FILE_NAME).writeBytes(byteArrayOf(1))
            assertTrue(EmbeddingsPackLocator.isPackInstalled(tmpDir))
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    private fun chunk(
        id: String,
        sourceId: String,
        domain: GuideDomain,
        vector: FloatArray,
    ): RagChunk =
        RagChunk(
            id = id,
            sourceId = sourceId,
            sourceTitle = sourceId,
            domain = domain,
            critical = true,
            heading = "Heading",
            headingPath = "Heading",
            content = "Content",
            ordinal = 0,
            sourceUrl = "https://example.org",
            sourceDate = "2026-01-01",
            sourceSha256 = "sha",
            embeddingModel = EmbeddingVector.DEFAULT_MODEL_ID,
            embedding = EmbeddingVector.l2Normalize(vector),
        )
}
