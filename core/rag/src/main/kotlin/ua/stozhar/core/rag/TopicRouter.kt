package ua.stozhar.core.rag

import ua.stozhar.core.model.GuideDomain

/**
 * Routes Ukrainian queries to one of [GuideDomain] (`medicine`, `survival`,
 * `safety`, `general`) using a weighted combination of deterministic keyword
 * rules and dense embedding cosine similarity.
 *
 * When the embeddings pack or domain centroids are unavailable, routing falls
 * back cleanly to [TopicSignalMode.RULES_ONLY]. When top confidence or margin
 * over the runner-up is below threshold, [TopicRouteDecision.fallbackToAllDomains]
 * is set to `true` so callers search all domains instead of over-filtering.
 */
class TopicRouter(
    private val queryEmbedder: QueryEmbedder = UnavailableQueryEmbedder,
    private val domainCentroids: suspend () -> Map<GuideDomain, FloatArray> = { emptyMap() },
    private val config: Config = Config(),
) {
    /** Tuning thresholds for hybrid rule + similarity topic routing. */
    data class Config(
        val ruleWeight: Double = DEFAULT_RULE_WEIGHT,
        val similarityWeight: Double = DEFAULT_SIMILARITY_WEIGHT,
        val minConfidence: Double = DEFAULT_MIN_CONFIDENCE,
        val minMargin: Double = DEFAULT_MIN_MARGIN,
    ) {
        init {
            require(ruleWeight >= 0.0 && similarityWeight >= 0.0) {
                "Routing weights must be non-negative"
            }
            require(ruleWeight + similarityWeight > 0.0) {
                "At least one routing weight must be positive"
            }
            require(minConfidence in 0.0..1.0) {
                "minConfidence must be in 0.0..1.0"
            }
            require(minMargin in 0.0..1.0) {
                "minMargin must be in 0.0..1.0"
            }
        }
    }

    /** Classifies [query] into a [TopicRouteDecision]. */
    suspend fun route(query: String): TopicRouteDecision {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return TopicRouteDecision(
                domain = null,
                confidence = 0.0,
                fallbackToAllDomains = true,
                signalMode = TopicSignalMode.NONE,
                useZimSearch = false,
                scores = GuideDomain.entries.map { DomainScore(it, 0.0, 0.0, 0.0) },
            )
        }

        val ruleScores = TopicKeywordRules.score(trimmed)
        val similarityScores = computeSimilarityScores(trimmed)
        val hasRuleSignal = ruleScores.values.any { it > 0.0 }
        val hasSimilaritySignal = similarityScores != null && similarityScores.values.any { it > 0.0 }
        val signalMode = resolveSignalMode(hasRuleSignal, hasSimilaritySignal)
        val scores = buildDomainScores(ruleScores, similarityScores, signalMode)
        val top = scores.first()
        val secondScore = scores.getOrNull(1)?.combinedScore ?: 0.0
        val margin = top.combinedScore - secondScore
        val isConfident = top.combinedScore >= config.minConfidence && margin >= config.minMargin
        val fallback = !isConfident
        val selectedDomain = if (fallback) null else top.domain

        return TopicRouteDecision(
            domain = selectedDomain,
            confidence = top.combinedScore,
            fallbackToAllDomains = fallback,
            signalMode = signalMode,
            useZimSearch = selectedDomain == GuideDomain.GENERAL,
            scores = scores,
        )
    }

    private suspend fun computeSimilarityScores(query: String): Map<GuideDomain, Double>? {
        val centroids = if (queryEmbedder.isAvailable) domainCentroids() else emptyMap()
        val queryVector = if (centroids.isNotEmpty()) queryEmbedder.embedQuery(query) else null
        return queryVector?.let { DomainEmbeddingCentroids.score(it, centroids) }
    }

    private fun resolveSignalMode(
        hasRuleSignal: Boolean,
        hasSimilaritySignal: Boolean,
    ): TopicSignalMode =
        when {
            hasRuleSignal && hasSimilaritySignal -> TopicSignalMode.RULES_AND_SIMILARITY
            hasRuleSignal -> TopicSignalMode.RULES_ONLY
            hasSimilaritySignal -> TopicSignalMode.SIMILARITY_ONLY
            else -> TopicSignalMode.NONE
        }

    private fun buildDomainScores(
        ruleScores: Map<GuideDomain, Double>,
        similarityScores: Map<GuideDomain, Double>?,
        signalMode: TopicSignalMode,
    ): List<DomainScore> {
        val totalWeight = config.ruleWeight + config.similarityWeight
        return GuideDomain.entries
            .map { domain ->
                val rule = ruleScores[domain] ?: 0.0
                val sim = similarityScores?.get(domain) ?: 0.0
                val hybridScore = (config.ruleWeight * rule + config.similarityWeight * sim) / totalWeight
                val combined =
                    when (signalMode) {
                        TopicSignalMode.RULES_AND_SIMILARITY -> hybridScore
                        TopicSignalMode.RULES_ONLY -> rule
                        TopicSignalMode.SIMILARITY_ONLY -> sim
                        TopicSignalMode.NONE -> 0.0
                    }
                DomainScore(
                    domain = domain,
                    ruleScore = rule,
                    similarityScore = sim,
                    combinedScore = combined,
                )
            }.sortedWith(
                compareByDescending<DomainScore> { it.combinedScore }
                    .thenByDescending { it.ruleScore }
                    .thenBy { it.domain.ordinal },
            )
    }

    companion object {
        const val DEFAULT_RULE_WEIGHT = 0.65
        const val DEFAULT_SIMILARITY_WEIGHT = 0.35
        const val DEFAULT_MIN_CONFIDENCE = 0.45
        const val DEFAULT_MIN_MARGIN = 0.12
    }
}
