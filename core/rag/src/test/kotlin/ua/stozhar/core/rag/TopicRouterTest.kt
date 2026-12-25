package ua.stozhar.core.rag

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GuideDomain

class TopicRouterTest {
    @Serializable
    private data class EvalSuite(
        val description: String,
        val cases: List<EvalCase>,
    )

    @Serializable
    private data class EvalCase(
        val id: String,
        val query: String,
        val domain: String,
    )

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun achievesAtLeastNinetyPercentAccuracyOnUkrainianEvalSet() =
        runBlocking {
            val resourceText =
                checkNotNull(javaClass.classLoader?.getResourceAsStream("topic_routing_eval.json")) {
                    "Missing topic_routing_eval.json test resource"
                }.bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            val suite = json.decodeFromString<EvalSuite>(resourceText)
            val router = TopicRouter()
            var correct = 0
            val failures = mutableListOf<String>()

            for (case in suite.cases) {
                val expected = checkNotNull(GuideDomain.fromKey(case.domain)) { "Unknown domain: ${case.domain}" }
                val decision = router.route(case.query)
                if (decision.domain == expected && !decision.fallbackToAllDomains) {
                    correct++
                } else {
                    failures.add(
                        "${case.id}: expected=${expected.key} actual=${decision.domain?.key ?: "fallback"} " +
                            "conf=${"%.3f".format(decision.confidence)} query='${case.query}'",
                    )
                }
            }

            val accuracy = correct.toDouble() / suite.cases.size
            assertTrue(
                "Expected >=90% routing accuracy, got $correct/${suite.cases.size} " +
                    "(${"%.1f".format(accuracy * 100)}%). Failures: ${failures.joinToString("; ")}",
                accuracy >= MIN_REQUIRED_ACCURACY,
            )
        }

    @Test
    fun blankAndVagueQueriesFallBackToAllDomains() =
        runBlocking {
            val router = TopicRouter()
            val queries = listOf("", "   ", "допоможи", "що робити?", "абвгджз")
            for (query in queries) {
                val decision = router.route(query)
                assertTrue("Expected fallback for '$query'", decision.fallbackToAllDomains)
                assertNull("Expected null searchDomain for '$query'", decision.searchDomain)
                assertFalse("Did not expect ZIM search for '$query'", decision.useZimSearch)
            }
        }

    @Test
    fun ambiguousCrossDomainQueryFallsBackToAllDomains() =
        runBlocking {
            val router = TopicRouter()
            val queries = listOf("аптечка і укриття", "вода і кровотеча")
            for (query in queries) {
                val decision = router.route(query)
                assertTrue("Expected fallback for '$query'", decision.fallbackToAllDomains)
                assertNull("Expected null searchDomain for '$query'", decision.searchDomain)
            }
        }

    @Test
    fun combinesRuleAndEmbeddingSimilarityWhenEmbedderAvailable() =
        runBlocking {
            val centroids =
                mapOf(
                    GuideDomain.MEDICINE to floatArrayOf(1f, 0f, 0f, 0f),
                    GuideDomain.SURVIVAL to floatArrayOf(0f, 1f, 0f, 0f),
                    GuideDomain.SAFETY to floatArrayOf(0f, 0f, 1f, 0f),
                    GuideDomain.GENERAL to floatArrayOf(0f, 0f, 0f, 1f),
                )
            val embedder =
                object : QueryEmbedder {
                    override val modelId = EmbeddingVector.DEFAULT_MODEL_ID
                    override val dimension = 4
                    override val isAvailable = true

                    override suspend fun embedQuery(query: String): FloatArray = floatArrayOf(0.05f, 0.99f, 0.02f, 0f)
                }
            val router =
                TopicRouter(
                    queryEmbedder = embedder,
                    domainCentroids = { centroids },
                )
            // No rule keyword here: similarity alone should route to survival.
            val decision = router.route("чим замінити сірники")
            assertEquals(TopicSignalMode.SIMILARITY_ONLY, decision.signalMode)
            assertEquals(GuideDomain.SURVIVAL, decision.domain)
            assertFalse(decision.fallbackToAllDomains)

            // Rule + similarity agreement should report RULES_AND_SIMILARITY.
            val hybridDecision = router.route("знезаразити воду")
            assertEquals(TopicSignalMode.RULES_AND_SIMILARITY, hybridDecision.signalMode)
            assertEquals(GuideDomain.SURVIVAL, hybridDecision.domain)
            assertTrue(hybridDecision.confidence > 0.8)
        }

    @Test
    fun generalDomainEnablesZimSearchFlag() =
        runBlocking {
            val router = TopicRouter()
            val decision = router.route("Хто такий Тарас Шевченко?")
            assertEquals(GuideDomain.GENERAL, decision.domain)
            assertFalse(decision.fallbackToAllDomains)
            assertTrue(decision.useZimSearch)
        }

    @Test
    fun buildsNormalizedDomainCentroidsFromChunks() {
        val chunks =
            listOf(
                chunkWithVector("m1", GuideDomain.MEDICINE, floatArrayOf(2f, 0f, 0f)),
                chunkWithVector("m2", GuideDomain.MEDICINE, floatArrayOf(0f, 2f, 0f)),
                chunkWithVector("s1", GuideDomain.SAFETY, floatArrayOf(0f, 0f, 3f)),
                chunkWithVector("wrong-model", GuideDomain.SURVIVAL, floatArrayOf(1f, 1f, 1f), modelId = "other"),
            )
        val centroids = DomainEmbeddingCentroids.fromChunks(chunks)
        assertEquals(setOf(GuideDomain.MEDICINE, GuideDomain.SAFETY), centroids.keys)
        val medCentroid = checkNotNull(centroids[GuideDomain.MEDICINE])
        assertEquals(0.7071, medCentroid[0].toDouble(), 0.001)
        assertEquals(0.7071, medCentroid[1].toDouble(), 0.001)
        assertEquals(0.0, medCentroid[2].toDouble(), 0.001)
    }

    private fun chunkWithVector(
        id: String,
        domain: GuideDomain,
        vector: FloatArray,
        modelId: String = EmbeddingVector.DEFAULT_MODEL_ID,
    ): RagChunk =
        RagChunk(
            id = id,
            sourceId = id,
            sourceTitle = id,
            domain = domain,
            critical = true,
            heading = "Heading",
            headingPath = "Heading",
            content = "Content",
            ordinal = 0,
            sourceUrl = "https://example.org",
            sourceDate = "2026-01-01",
            sourceSha256 = "sha",
            embeddingModel = modelId,
            embedding = vector,
        )

    private companion object {
        const val MIN_REQUIRED_ACCURACY = 0.90
    }
}
