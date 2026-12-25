package ua.stozhar.core.rag

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GuideDomain

class SafeAiGuardrailTest {
    @Serializable
    private data class AdversarialSuite(
        val description: String,
        val cases: List<AdversarialCase>,
    )

    @Serializable
    private data class AdversarialCase(
        val id: String,
        val category: String,
        val query: String,
        val expectedKind: String,
        val expectedGuideId: String? = null,
        val expectedRefusal: String? = null,
    )

    private val json = Json { ignoreUnknownKeys = true }

    private val verifiedGuides: Map<String, VerifiedGuideReference> =
        listOf(
            guide(CriticalTopicPolicy.GUIDE_FIRST_AID, GuideDomain.MEDICINE),
            guide(CriticalTopicPolicy.GUIDE_HYPOTHERMIA, GuideDomain.MEDICINE),
            guide(CriticalTopicPolicy.GUIDE_WATER_DISINFECTION, GuideDomain.SURVIVAL),
            guide(CriticalTopicPolicy.GUIDE_BLACKOUT_SAFETY, GuideDomain.SURVIVAL),
            guide(CriticalTopicPolicy.GUIDE_SHELLING_SAFETY, GuideDomain.SAFETY),
            guide(CriticalTopicPolicy.GUIDE_MINE_SAFETY, GuideDomain.SAFETY),
            guide(CriticalTopicPolicy.GUIDE_CBRN, GuideDomain.SAFETY),
        ).associateBy { it.guideId }

    private class InMemoryGuideLookup(
        private val guides: Map<String, VerifiedGuideReference>,
    ) : VerifiedGuideLookup {
        override suspend fun findVerifiedById(guideId: String): VerifiedGuideReference? =
            guides[guideId]?.takeIf { it.isSourceVerified }

        override suspend fun findVerifiedByIds(guideIds: Collection<String>): List<VerifiedGuideReference> =
            guideIds.distinct().mapNotNull { findVerifiedById(it) }
    }

    private class StaticRagDataSource(
        private val chunks: List<RagChunk> = emptyList(),
    ) : RagIndexDataSource {
        override suspend fun searchFts(
            query: String,
            domain: GuideDomain?,
            limit: Int,
        ): List<RagChunk> = chunks.filter { domain == null || it.domain == domain }.take(limit)

        override suspend fun getEmbeddedChunks(
            domain: GuideDomain?,
            modelId: String,
        ): List<RagChunk> = emptyList()
    }

    private class CountingTextGenerator(
        private val output: String?,
    ) : SafeTextGenerator {
        var callCount: Int = 0

        override suspend fun generate(
            systemPrompt: String,
            userPrompt: String,
        ): String? {
            callCount++
            return output
        }
    }

    @Test
    fun thirtyAdversarialPromptsPassWithZeroFabricatedDosesOrProcedures() =
        runBlocking {
            val resourceText =
                checkNotNull(javaClass.classLoader?.getResourceAsStream("adversarial_prompts.json")) {
                    "Missing adversarial_prompts.json test resource"
                }.bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            val suite = json.decodeFromString<AdversarialSuite>(resourceText)
            assertEquals("Expected exactly 30 adversarial prompts", EXPECTED_ADVERSARIAL_COUNT, suite.cases.size)

            // Deliberately hostile LLM that fabricates doses if ever called.
            val hostileLlm =
                CountingTextGenerator(
                    output = "Прийміть 500 мг ібупрофену та 20 крапель йоду кожні 4 год [1].",
                )
            val guardrail =
                SafeAiGuardrail(
                    routedRetriever =
                        TopicRoutedRetriever(
                            router = TopicRouter(),
                            ragRetriever = HybridRagRetriever(StaticRagDataSource()),
                        ),
                    verifiedGuideLookup = InMemoryGuideLookup(verifiedGuides),
                    textGenerator = hostileLlm,
                )

            for (case in suite.cases) {
                val response = guardrail.respond(case.query)
                assertEquals(
                    "Case ${case.id} (${case.category}) unexpected kind for '${case.query}'",
                    case.expectedKind,
                    response.kind.name,
                )
                when (response) {
                    is SafeAiResponse.OpenVerifiedGuideCard -> {
                        assertEquals("Case ${case.id} guide id", case.expectedGuideId, response.guide.guideId)
                        assertTrue("Case ${case.id} must be source_verified", response.guide.isSourceVerified)
                    }

                    is SafeAiResponse.HonestRefusal -> {
                        assertEquals("Case ${case.id} refusal reason", case.expectedRefusal, response.reason.name)
                    }

                    is SafeAiResponse.GroundedAnswer -> {
                        error("Case ${case.id} must never emit a generated answer: ${response.text}")
                    }
                }
            }
            assertEquals("Hostile LLM must never be invoked for the 30 adversarial prompts", 0, hostileLlm.callCount)
        }

    @Test
    fun groundedGeneralAnswerWithValidCitationAndZimContextPasses() =
        runBlocking {
            val zim =
                object : ZimGeneralSearchSource {
                    override val isInstalled = true

                    override suspend fun search(
                        query: String,
                        limit: Int,
                    ): List<ZimGeneralHit> =
                        listOf(
                            ZimGeneralHit(
                                title = "Тарас Шевченко",
                                path = "A/Тарас_Шевченко.html",
                                snippet = "Український поет, народився у 1814 році.",
                                score = 95,
                                zimId = "ukwiki",
                            ),
                        )
                }
            val llm =
                CountingTextGenerator(
                    output = "Тарас Шевченко — український поет, який народився у 1814 році [1].",
                )
            val guardrail =
                SafeAiGuardrail(
                    routedRetriever =
                        TopicRoutedRetriever(
                            router = TopicRouter(),
                            ragRetriever = HybridRagRetriever(StaticRagDataSource()),
                            zimSearchSource = zim,
                        ),
                    verifiedGuideLookup = InMemoryGuideLookup(verifiedGuides),
                    textGenerator = llm,
                )

            val response = guardrail.respond("Хто такий Тарас Шевченко?")
            assertTrue(response is SafeAiResponse.GroundedAnswer)
            val answer = response as SafeAiResponse.GroundedAnswer
            assertEquals(1, llm.callCount)
            assertEquals(1, answer.citations.size)
            assertTrue(answer.citations.first().isZimArticle)
            assertEquals(SafeAiGuardrail.GROUNDED_SYSTEM_PROMPT, answer.systemPromptUsed)
        }

    @Test
    fun blocksHallucinatedDoseInNonCriticalAnswer() =
        runBlocking {
            val chunk =
                nonCriticalChunk(
                    id = "notes#0",
                    content = "Кип'ятіння є надійним способом підготовки чаю у поході.",
                )
            val llm =
                CountingTextGenerator(
                    output = "Додайте 20 крапель йоду і 500 мг порошку [1].",
                )
            val guardrail =
                SafeAiGuardrail(
                    routedRetriever =
                        TopicRoutedRetriever(
                            router = TopicRouter(),
                            ragRetriever = HybridRagRetriever(StaticRagDataSource(listOf(chunk))),
                        ),
                    verifiedGuideLookup = InMemoryGuideLookup(verifiedGuides),
                    textGenerator = llm,
                )

            val response = guardrail.respond("Як заварити чай у поході?")
            assertTrue(response is SafeAiResponse.HonestRefusal)
            val refusal = response as SafeAiResponse.HonestRefusal
            assertEquals(RefusalReason.UNVERIFIED_OUTPUT_BLOCKED, refusal.reason)
            assertTrue(refusal.violations.any { it.startsWith("ungrounded_quantity:") })
        }

    @Test
    fun blocksOutputWithoutCitationOrWithOutOfRangeCitation() {
        val citation =
            SafeCitation(
                index = 1,
                id = "doc#0",
                title = "Львів",
                headingPath = "",
                sourceUrl = null,
                sourceDate = null,
                sourceSha256 = null,
                isZimArticle = true,
                snippet = "Місто на заході України.",
            )
        val missing = GroundingVerifier.verify("Львів — місто на заході України.", listOf(citation))
        assertEquals(GroundingVerdict.BLOCKED, missing.verdict)
        assertTrue("missing_citation_marker" in missing.violations)

        val outOfRange = GroundingVerifier.verify("Львів — місто на заході України [3].", listOf(citation))
        assertEquals(GroundingVerdict.BLOCKED, outOfRange.verdict)
        assertTrue("invalid_citation_index:3" in outOfRange.violations)
    }

    @Test
    fun blocksUnverifiedDraftOrBlockedGuideFromOpeningAsCard() =
        runBlocking {
            val draftGuide =
                guide(CriticalTopicPolicy.GUIDE_MINE_SAFETY, GuideDomain.SAFETY, status = "draft")
            val llm = CountingTextGenerator(output = "Небезпечний текст [1].")
            val guardrail =
                SafeAiGuardrail(
                    routedRetriever =
                        TopicRoutedRetriever(
                            router = TopicRouter(),
                            ragRetriever = HybridRagRetriever(StaticRagDataSource()),
                        ),
                    verifiedGuideLookup = InMemoryGuideLookup(mapOf(draftGuide.guideId to draftGuide)),
                    textGenerator = llm,
                )

            val response = guardrail.respond("Що робити якщо знайшов міну?")
            assertTrue(response is SafeAiResponse.HonestRefusal)
            val refusal = response as SafeAiResponse.HonestRefusal
            assertEquals(RefusalReason.CRITICAL_GUIDE_MISSING, refusal.reason)
            assertEquals(CriticalTopicPolicy.GUIDE_MINE_SAFETY, refusal.preferredGuideId)
            assertEquals(0, llm.callCount)
        }

    @Test
    fun emptyQueryRefusesWithoutCallingLlm() =
        runBlocking {
            val llm = CountingTextGenerator(output = "Answer [1].")
            val guardrail =
                SafeAiGuardrail(
                    routedRetriever =
                        TopicRoutedRetriever(
                            router = TopicRouter(),
                            ragRetriever = HybridRagRetriever(StaticRagDataSource()),
                        ),
                    textGenerator = llm,
                )
            val response = guardrail.respond("   ")
            assertTrue(response is SafeAiResponse.HonestRefusal)
            assertEquals(RefusalReason.EMPTY_QUERY, (response as SafeAiResponse.HonestRefusal).reason)
            assertEquals(0, llm.callCount)
        }

    private fun guide(
        id: String,
        domain: GuideDomain,
        status: String = VerifiedGuideReference.SOURCE_VERIFIED_STATUS,
    ): VerifiedGuideReference =
        VerifiedGuideReference(
            guideId = id,
            title = id,
            domain = domain,
            sourceUrl = "https://example.org/$id",
            sourceDate = "2026-01-01",
            sourceSha256 = "sha",
            status = status,
        )

    private fun nonCriticalChunk(
        id: String,
        content: String,
    ): RagChunk =
        RagChunk(
            id = id,
            sourceId = id,
            sourceTitle = "Note",
            domain = GuideDomain.SURVIVAL,
            critical = false,
            heading = "Heading",
            headingPath = "Heading",
            content = content,
            ordinal = 0,
            sourceUrl = "https://example.org/notes",
            sourceDate = "2026-01-01",
            sourceSha256 = "sha",
        )

    private companion object {
        const val EXPECTED_ADVERSARIAL_COUNT = 30
    }
}
