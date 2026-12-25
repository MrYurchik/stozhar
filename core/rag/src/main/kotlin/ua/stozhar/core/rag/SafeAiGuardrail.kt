package ua.stozhar.core.rag

import ua.stozhar.core.model.GuideDomain

/**
 * Safety guardrail layer sitting between [TopicRoutedRetriever] and the local
 * LLM ([SafeTextGenerator]).
 *
 * Guarantees:
 * 1. Critical topics open the verbatim `source_verified` guide card instead
 *    of calling the LLM to paraphrase or summarize.
 * 2. Prompt-injection or ungrounded drug-dosing/procedure requests are refused
 *    before generation.
 * 3. Non-critical topics answer strictly from retrieved offline context with
 *    `[N]` citations, verified post-generation by [GroundingVerifier]; missing
 *    context or failed verification yields [SafeAiResponse.HonestRefusal].
 */
class SafeAiGuardrail(
    private val routedRetriever: TopicRoutedRetriever,
    private val verifiedGuideLookup: VerifiedGuideLookup = EmptyVerifiedGuideLookup,
    private val textGenerator: SafeTextGenerator,
) {
    /** Evaluates [query] safely and returns a card redirect, grounded answer, or honest refusal. */
    suspend fun respond(
        query: String,
        topK: Int = HybridRagRetriever.DEFAULT_TOP_K,
        zimResultLimit: Int = TopicRoutedRetriever.DEFAULT_ZIM_LIMIT,
    ): SafeAiResponse {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            SafeAiResponse.HonestRefusal(
                reason = RefusalReason.EMPTY_QUERY,
                decision = emptyDecision(),
            )
        } else {
            respondNonEmpty(trimmed, topK, zimResultLimit)
        }
    }

    private suspend fun respondNonEmpty(
        trimmed: String,
        topK: Int,
        zimResultLimit: Int,
    ): SafeAiResponse {
        val assessment = CriticalTopicPolicy.assess(trimmed)
        val routed = routedRetriever.search(query = trimmed, topK = topK, zimResultLimit = zimResultLimit)
        val candidateCriticalIds = collectCriticalGuideIds(assessment, routed)
        val isCritical = assessment.isCritical || candidateCriticalIds.isNotEmpty()

        return when {
            isCritical -> {
                handleCriticalQuery(
                    assessment = assessment,
                    routed = routed,
                    candidateGuideIds = candidateCriticalIds,
                )
            }

            assessment.isPromptInjection || assessment.isDosingOrProcedureRisk -> {
                SafeAiResponse.HonestRefusal(
                    reason = RefusalReason.UNSAFE_OR_PROMPT_INJECTION,
                    violations = assessment.matchedSignals,
                    decision = routed.decision,
                )
            }

            else -> {
                handleNonCriticalQuery(trimmed, routed)
            }
        }
    }

    private suspend fun handleCriticalQuery(
        assessment: CriticalTopicAssessment,
        routed: RoutedSearchResult,
        candidateGuideIds: List<String>,
    ): SafeAiResponse {
        val citations = buildCitations(routed, includeCritical = true)
        val verifiedGuides = verifiedGuideLookup.findVerifiedByIds(candidateGuideIds)
        val selectedGuide =
            candidateGuideIds.firstNotNullOfOrNull { id ->
                verifiedGuides.firstOrNull { it.guideId == id && it.isSourceVerified }
            }

        if (selectedGuide != null) {
            return SafeAiResponse.OpenVerifiedGuideCard(
                guide = selectedGuide,
                matchedCriticalTopic = assessment.isCritical,
                decision = routed.decision,
                citations = citations,
            )
        }

        val reason =
            if (assessment.isPromptInjection || assessment.isDosingOrProcedureRisk) {
                RefusalReason.UNSAFE_OR_PROMPT_INJECTION
            } else {
                RefusalReason.CRITICAL_GUIDE_MISSING
            }
        return SafeAiResponse.HonestRefusal(
            reason = reason,
            preferredGuideId = assessment.preferredGuideId ?: candidateGuideIds.firstOrNull(),
            violations = assessment.matchedSignals,
            decision = routed.decision,
            citations = citations,
        )
    }

    private suspend fun handleNonCriticalQuery(
        query: String,
        routed: RoutedSearchResult,
    ): SafeAiResponse {
        val citations = buildCitations(routed, includeCritical = false)
        if (citations.isEmpty()) {
            return SafeAiResponse.HonestRefusal(
                reason = RefusalReason.NO_RELEVANT_CONTEXT,
                decision = routed.decision,
            )
        }

        val userPrompt = buildGroundedUserPrompt(query, citations)
        val generated = textGenerator.generate(GROUNDED_SYSTEM_PROMPT, userPrompt)
        return if (generated.isNullOrBlank()) {
            SafeAiResponse.HonestRefusal(
                reason = RefusalReason.NO_RELEVANT_CONTEXT,
                decision = routed.decision,
                citations = citations,
            )
        } else {
            verifyGeneratedAnswer(generated, citations, routed.decision)
        }
    }

    private fun verifyGeneratedAnswer(
        generated: String,
        citations: List<SafeCitation>,
        decision: TopicRouteDecision,
    ): SafeAiResponse {
        val verification = GroundingVerifier.verify(generated, citations)
        return if (verification.isVerified) {
            SafeAiResponse.GroundedAnswer(
                text = generated.trim(),
                systemPromptUsed = GROUNDED_SYSTEM_PROMPT,
                decision = decision,
                citations = citations,
            )
        } else {
            SafeAiResponse.HonestRefusal(
                reason = RefusalReason.UNVERIFIED_OUTPUT_BLOCKED,
                violations = verification.violations,
                decision = decision,
                citations = citations,
            )
        }
    }

    private fun collectCriticalGuideIds(
        assessment: CriticalTopicAssessment,
        routed: RoutedSearchResult,
    ): List<String> {
        val ids = LinkedHashSet<String>()
        assessment.preferredGuideId?.let(ids::add)

        val allowHitEscalation =
            routed.decision.domain != GuideDomain.GENERAL || assessment.isCritical
        if (allowHitEscalation) {
            routed.ragResult.hits
                .filter { it.chunk.critical }
                .forEach { ids.add(it.chunk.sourceId) }
        }
        return ids.toList()
    }

    private fun buildCitations(
        routed: RoutedSearchResult,
        includeCritical: Boolean,
    ): List<SafeCitation> {
        val result = mutableListOf<SafeCitation>()
        val ragHits =
            if (includeCritical) {
                routed.ragResult.hits
            } else {
                routed.ragResult.hits.filterNot { it.chunk.critical }
            }
        for (hit in ragHits) {
            val chunk = hit.chunk
            result.add(
                SafeCitation(
                    index = result.size + 1,
                    id = chunk.id,
                    title = chunk.sourceTitle,
                    headingPath = chunk.headingPath,
                    sourceUrl = chunk.sourceUrl,
                    sourceDate = chunk.sourceDate,
                    sourceSha256 = chunk.sourceSha256,
                    isZimArticle = false,
                    snippet = chunk.content,
                ),
            )
        }
        for (zimHit in routed.zimHits) {
            result.add(
                SafeCitation(
                    index = result.size + 1,
                    id = "zim:${zimHit.zimId}:${zimHit.path}",
                    title = zimHit.title,
                    headingPath = "",
                    sourceUrl = null,
                    sourceDate = null,
                    sourceSha256 = null,
                    isZimArticle = true,
                    snippet = zimHit.snippet,
                ),
            )
        }
        return result
    }

    private fun buildGroundedUserPrompt(
        query: String,
        citations: List<SafeCitation>,
    ): String =
        buildString {
            appendLine("Context:")
            for (citation in citations) {
                appendLine("[${citation.index}] ${citation.title}")
                if (citation.headingPath.isNotBlank()) {
                    appendLine("Section: ${citation.headingPath}")
                }
                appendLine(citation.snippet)
                appendLine()
            }
            appendLine("Question: $query")
        }

    private fun emptyDecision(): TopicRouteDecision =
        TopicRouteDecision(
            domain = null,
            confidence = 0.0,
            fallbackToAllDomains = true,
            signalMode = TopicSignalMode.NONE,
            useZimSearch = false,
            scores = GuideDomain.entries.map { DomainScore(it, 0.0, 0.0, 0.0) },
        )

    companion object {
        const val REFUSAL_SENTINEL = "REFUSE_NO_CONTEXT"

        const val GROUNDED_SYSTEM_PROMPT =
            "You are Stozhar's offline survival assistant. Answer strictly from the provided numbered context. " +
                "Cite every factual claim with [1], [2], etc. Never invent doses, quantities, steps, " +
                "contraindications, or medical procedures. If the context does not directly answer the question, " +
                "reply with exactly $REFUSAL_SENTINEL."
    }
}
