package ua.stozhar.core.rag

/**
 * Reciprocal Rank Fusion (RRF) combiner for merging FTS5 lexical rankings and
 * dense vector similarity rankings into a single deterministic list.
 */
object ReciprocalRankFusion {
    /** Standard RRF smoothing constant. */
    const val DEFAULT_K = 60

    /** Default weight assigned to FTS5 lexical hits. */
    const val DEFAULT_FTS_WEIGHT = 1.0

    /** Default weight assigned to E5 vector similarity hits. */
    const val DEFAULT_VECTOR_WEIGHT = 1.0

    /** Tuning parameters for Reciprocal Rank Fusion. */
    data class Config(
        val k: Int = DEFAULT_K,
        val ftsWeight: Double = DEFAULT_FTS_WEIGHT,
        val vectorWeight: Double = DEFAULT_VECTOR_WEIGHT,
    )

    /**
     * Fuses [ftsHits] and [vectorHits] (both ordered best-first) and returns
     * up to [topK] [RagSearchHit] results ordered by descending fused score.
     */
    fun fuse(
        ftsHits: List<RagChunk>,
        vectorHits: List<Pair<RagChunk, Double>>,
        topK: Int,
        config: Config = Config(),
    ): List<RagSearchHit> {
        require(topK > 0) { "topK must be positive" }
        require(config.k > 0) { "RRF k must be positive" }

        val accumulators = LinkedHashMap<String, HitAccumulator>()

        ftsHits.forEachIndexed { index, chunk ->
            val rank = index + 1
            val entry = accumulators.getOrPut(chunk.id) { HitAccumulator(chunk) }
            entry.ftsRank = rank
            entry.score += config.ftsWeight / (config.k + rank)
        }

        vectorHits.forEachIndexed { index, (chunk, cosine) ->
            val rank = index + 1
            val entry = accumulators.getOrPut(chunk.id) { HitAccumulator(chunk) }
            entry.vectorRank = rank
            entry.cosineSimilarity = cosine
            entry.score += config.vectorWeight / (config.k + rank)
        }

        return accumulators.values
            .sortedWith(
                compareByDescending<HitAccumulator> { it.score }
                    .thenByDescending { it.chunk.critical }
                    .thenBy { it.chunk.id },
            ).take(topK)
            .map { entry ->
                RagSearchHit(
                    chunk = entry.chunk,
                    score = entry.score,
                    ftsRank = entry.ftsRank,
                    vectorRank = entry.vectorRank,
                    cosineSimilarity = entry.cosineSimilarity,
                )
            }
    }

    private data class HitAccumulator(
        val chunk: RagChunk,
        var score: Double = 0.0,
        var ftsRank: Int? = null,
        var vectorRank: Int? = null,
        var cosineSimilarity: Double? = null,
    )
}
