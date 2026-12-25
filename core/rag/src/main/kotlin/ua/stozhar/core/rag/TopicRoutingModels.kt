package ua.stozhar.core.rag

import ua.stozhar.core.model.GuideDomain

/**
 * Indicates which signals contributed to a [TopicRouteDecision].
 */
enum class TopicSignalMode {
    /** Weighted combination of keyword rules and dense embedding similarity. */
    RULES_AND_SIMILARITY,

    /** Rule-based fallback used when query embeddings or domain centroids are unavailable. */
    RULES_ONLY,

    /** Similarity-only path used when no keyword rule matched. */
    SIMILARITY_ONLY,

    /** Empty/blank query or no signal produced a score. */
    NONE,
}

/**
 * Score breakdown for a single [GuideDomain] evaluated by [TopicRouter].
 */
data class DomainScore(
    val domain: GuideDomain,
    val ruleScore: Double,
    val similarityScore: Double,
    val combinedScore: Double,
)

/**
 * Result of routing a user query across `medicine`, `survival`, `safety` and `general`.
 *
 * When [fallbackToAllDomains] is `true`, callers must pass `domain = null` to
 * [HybridRagRetriever.search] so retrieval searches across every domain instead
 * of risking a false-negative filter.
 */
data class TopicRouteDecision(
    val domain: GuideDomain?,
    val confidence: Double,
    val fallbackToAllDomains: Boolean,
    val signalMode: TopicSignalMode,
    val useZimSearch: Boolean,
    val scores: List<DomainScore>,
) {
    /** Domain filter ready to pass directly into [HybridRagRetriever.search]. */
    val searchDomain: GuideDomain?
        get() = if (fallbackToAllDomains) null else domain
}

/**
 * Lightweight ZIM search match returned for `general` queries when an offline
 * Wikipedia archive is installed on the device.
 */
data class ZimGeneralHit(
    val title: String,
    val path: String,
    val snippet: String,
    val score: Int,
    val zimId: String,
)

/**
 * Abstraction over offline Wikipedia ZIM search used by [TopicRoutedRetriever].
 */
interface ZimGeneralSearchSource {
    /** True when a searchable Wikipedia ZIM archive is currently installed. */
    val isInstalled: Boolean

    /** Returns up to [limit] full-text search hits for [query]. */
    suspend fun search(
        query: String,
        limit: Int,
    ): List<ZimGeneralHit>
}

/**
 * Default [ZimGeneralSearchSource] used when no Wikipedia ZIM archive is installed.
 */
object UnavailableZimGeneralSearchSource : ZimGeneralSearchSource {
    override val isInstalled: Boolean = false

    override suspend fun search(
        query: String,
        limit: Int,
    ): List<ZimGeneralHit> = emptyList()
}

/**
 * Combined output produced by [TopicRoutedRetriever].
 */
data class RoutedSearchResult(
    val decision: TopicRouteDecision,
    val ragResult: RagSearchResult,
    val zimHits: List<ZimGeneralHit>,
    val zimAvailable: Boolean,
    val usedZimSearch: Boolean,
)
