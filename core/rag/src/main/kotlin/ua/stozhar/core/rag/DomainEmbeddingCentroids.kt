package ua.stozhar.core.rag

import ua.stozhar.core.model.GuideDomain

/**
 * Builds and holds L2-normalized centroid vectors per [GuideDomain] for
 * embedding-similarity topic routing.
 */
object DomainEmbeddingCentroids {
    /**
     * Averages chunk vectors per domain (skipping chunks without a matching
     * [modelId] or mismatched vector size) and L2-normalizes each centroid.
     */
    fun fromChunks(
        chunks: List<RagChunk>,
        modelId: String = EmbeddingVector.DEFAULT_MODEL_ID,
    ): Map<GuideDomain, FloatArray> {
        val grouped =
            chunks
                .filter { it.embeddingModel == modelId && it.embedding?.isNotEmpty() == true }
                .groupBy(keySelector = { it.domain }, valueTransform = { checkNotNull(it.embedding) })
        return grouped.mapValuesNotNull { vectors ->
            averageAndNormalize(vectors)
        }
    }

    /**
     * Computes cosine similarity in `[0.0, 1.0]` between [queryVector] and each
     * domain centroid. Negative similarities are clamped to `0.0`.
     */
    fun score(
        queryVector: FloatArray,
        centroids: Map<GuideDomain, FloatArray>,
    ): Map<GuideDomain, Double> =
        GuideDomain.entries.associateWith { domain ->
            val centroid = centroids[domain]
            if (centroid == null || centroid.size != queryVector.size) {
                0.0
            } else {
                EmbeddingVector.cosineSimilarity(queryVector, centroid).coerceIn(0.0, 1.0)
            }
        }

    private fun averageAndNormalize(vectors: List<FloatArray>): FloatArray? {
        val dimension = vectors.first().size
        val compatible = vectors.filter { it.size == dimension }
        if (compatible.isEmpty()) return null
        val sum = FloatArray(dimension)
        for (vector in compatible) {
            for (index in 0 until dimension) {
                sum[index] += vector[index]
            }
        }
        return EmbeddingVector.l2Normalize(sum)
    }

    private inline fun <K, V, R> Map<K, V>.mapValuesNotNull(transform: (V) -> R?): Map<K, R> {
        val result = LinkedHashMap<K, R>()
        for ((key, value) in this) {
            transform(value)?.let { result[key] = it }
        }
        return result
    }
}
