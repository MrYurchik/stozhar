package ua.stozhar.core.rag

import ua.stozhar.core.model.GuideDomain

/**
 * Backend-agnostic storage interface used by [HybridRagRetriever] so both
 * Room-backed Android execution and fast JVM evaluation tests share the exact
 * same retrieval and fallback logic.
 */
interface RagIndexDataSource {
    /** Returns up to [limit] FTS5-ranked chunks matching [query] and optional [domain]. */
    suspend fun searchFts(
        query: String,
        domain: GuideDomain?,
        limit: Int,
    ): List<RagChunk>

    /** Returns chunks carrying a vector produced by [modelId], optionally filtered by [domain]. */
    suspend fun getEmbeddedChunks(
        domain: GuideDomain?,
        modelId: String,
    ): List<RagChunk>
}

/**
 * Hybrid RAG retriever combining FTS5 BM25 ranking with
 * `multilingual-e5-small` cosine similarity via [ReciprocalRankFusion].
 *
 * When the embeddings pack is absent ([QueryEmbedder.isAvailable] is `false`),
 * query embedding returns `null`, or no indexed chunks carry a matching vector
 * for [QueryEmbedder.modelId], retrieval falls back automatically to
 * [RetrievalMode.FTS5_ONLY].
 */
class HybridRagRetriever(
    private val dataSource: RagIndexDataSource,
    private val queryEmbedder: QueryEmbedder = UnavailableQueryEmbedder,
    private val ftsCandidateLimit: Int = DEFAULT_CANDIDATE_LIMIT,
    private val vectorCandidateLimit: Int = DEFAULT_CANDIDATE_LIMIT,
) {
    /**
     * Searches the RAG index for [query], optionally scoped to [domain], and
     * returns up to [topK] hits alongside the [RetrievalMode] that ran.
     */
    suspend fun search(
        query: String,
        domain: GuideDomain? = null,
        topK: Int = DEFAULT_TOP_K,
    ): RagSearchResult {
        require(topK > 0) { "topK must be positive" }
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            RagSearchResult(hits = emptyList(), mode = RetrievalMode.FTS5_ONLY)
        } else {
            searchNonEmpty(trimmed, domain, topK)
        }
    }

    private suspend fun searchNonEmpty(
        trimmedQuery: String,
        domain: GuideDomain?,
        topK: Int,
    ): RagSearchResult {
        val ftsHits = dataSource.searchFts(trimmedQuery, domain, maxOf(ftsCandidateLimit, topK))
        val queryVector = if (queryEmbedder.isAvailable) queryEmbedder.embedQuery(trimmedQuery) else null
        val vectorHits =
            if (queryVector == null) {
                emptyList()
            } else {
                rankVectors(queryVector, domain, topK)
            }
        return if (vectorHits.isEmpty()) {
            ftsOnlyResult(ftsHits, topK)
        } else {
            RagSearchResult(
                hits = ReciprocalRankFusion.fuse(ftsHits = ftsHits, vectorHits = vectorHits, topK = topK),
                mode = RetrievalMode.HYBRID,
            )
        }
    }

    private suspend fun rankVectors(
        queryVector: FloatArray,
        domain: GuideDomain?,
        topK: Int,
    ): List<Pair<RagChunk, Double>> =
        dataSource
            .getEmbeddedChunks(domain, queryEmbedder.modelId)
            .mapNotNull { chunk ->
                val vector = chunk.embedding ?: return@mapNotNull null
                if (vector.size != queryVector.size) return@mapNotNull null
                chunk to EmbeddingVector.cosineSimilarity(queryVector, vector)
            }.sortedWith(
                compareByDescending<Pair<RagChunk, Double>> { it.second }
                    .thenByDescending { it.first.critical }
                    .thenBy { it.first.id },
            ).take(maxOf(vectorCandidateLimit, topK))

    private fun ftsOnlyResult(
        ftsHits: List<RagChunk>,
        topK: Int,
    ): RagSearchResult {
        val hits =
            ftsHits.take(topK).mapIndexed { index, chunk ->
                val rank = index + 1
                RagSearchHit(
                    chunk = chunk,
                    score = ReciprocalRankFusion.DEFAULT_FTS_WEIGHT / (ReciprocalRankFusion.DEFAULT_K + rank),
                    ftsRank = rank,
                )
            }
        return RagSearchResult(hits = hits, mode = RetrievalMode.FTS5_ONLY)
    }

    companion object {
        const val DEFAULT_TOP_K = 5
        const val DEFAULT_CANDIDATE_LIMIT = 20
    }
}
