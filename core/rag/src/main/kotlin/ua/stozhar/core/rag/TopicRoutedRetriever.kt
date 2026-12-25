package ua.stozhar.core.rag

/**
 * Orchestrates [TopicRouter], [HybridRagRetriever] and optional offline Wikipedia
 * [ZimGeneralSearchSource]:
 *
 * - High-confidence `medicine`, `survival` or `safety` queries filter RAG
 *   retrieval to that domain.
 * - Low-confidence / ambiguous queries fall back to searching all domains
 *   (`domain = null`).
 * - High-confidence `general` queries run offline Wikipedia ZIM search when
 *   [ZimGeneralSearchSource.isInstalled] is `true`.
 */
class TopicRoutedRetriever(
    private val router: TopicRouter,
    private val ragRetriever: HybridRagRetriever,
    private val zimSearchSource: ZimGeneralSearchSource = UnavailableZimGeneralSearchSource,
    private val ragTopK: Int = HybridRagRetriever.DEFAULT_TOP_K,
    private val zimLimit: Int = DEFAULT_ZIM_LIMIT,
) {
    /** Routes [query] and executes the appropriate offline retrieval path(s). */
    suspend fun search(
        query: String,
        topK: Int = ragTopK,
        zimResultLimit: Int = zimLimit,
    ): RoutedSearchResult {
        val decision = router.route(query)
        val ragResult = ragRetriever.search(query = query, domain = decision.searchDomain, topK = topK)
        val shouldSearchZim = decision.useZimSearch && zimSearchSource.isInstalled && zimResultLimit > 0
        val zimHits =
            if (shouldSearchZim) {
                zimSearchSource.search(query = query, limit = zimResultLimit)
            } else {
                emptyList()
            }
        return RoutedSearchResult(
            decision = decision,
            ragResult = ragResult,
            zimHits = zimHits,
            zimAvailable = zimSearchSource.isInstalled,
            usedZimSearch = shouldSearchZim,
        )
    }

    companion object {
        const val DEFAULT_ZIM_LIMIT = 5
    }
}
