package ua.stozhar.core.rag

import ua.stozhar.core.model.GuideDomain

/**
 * Source document metadata passed to [MarkdownHeadingChunker] when building
 * heading-based chunks for the offline RAG index.
 */
data class RagSourceDocument(
    val id: String,
    val title: String,
    val domain: GuideDomain,
    val critical: Boolean,
    val sourceUrl: String,
    val sourceDate: String,
    val sourceSha256: String,
    val bodyMarkdown: String,
)

/**
 * A single heading-based verbatim chunk stored in the hybrid RAG index.
 *
 * [id] is deterministic (`"$sourceId#$ordinal"`). [contentSha256] is the
 * lowercase hex SHA-256 of the UTF-8 embedding input text (heading breadcrumb
 * plus body) and is used to guard against attaching stale precomputed vectors.
 */
data class RagChunk(
    val id: String,
    val sourceId: String,
    val sourceTitle: String,
    val domain: GuideDomain,
    val critical: Boolean,
    val heading: String,
    val headingPath: String,
    val content: String,
    val ordinal: Int,
    val sourceUrl: String,
    val sourceDate: String,
    val sourceSha256: String,
    val embeddingModel: String? = null,
    val embedding: FloatArray? = null,
) {
    /** Canonical passage text fed to the E5 embedding model. */
    fun passageText(): String =
        if (headingPath.isBlank()) {
            "$sourceTitle\n$content"
        } else {
            "$sourceTitle\n$headingPath\n$content"
        }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RagChunk) return false
        return sameMetadata(other) && embedding.contentEquals(other.embedding)
    }

    private fun sameMetadata(other: RagChunk): Boolean =
        id == other.id &&
            sourceId == other.sourceId &&
            sourceTitle == other.sourceTitle &&
            domain == other.domain &&
            critical == other.critical &&
            heading == other.heading &&
            headingPath == other.headingPath &&
            content == other.content &&
            ordinal == other.ordinal &&
            sourceUrl == other.sourceUrl &&
            sourceDate == other.sourceDate &&
            sourceSha256 == other.sourceSha256 &&
            embeddingModel == other.embeddingModel

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + sourceId.hashCode()
        result = 31 * result + sourceTitle.hashCode()
        result = 31 * result + domain.hashCode()
        result = 31 * result + critical.hashCode()
        result = 31 * result + heading.hashCode()
        result = 31 * result + headingPath.hashCode()
        result = 31 * result + content.hashCode()
        result = 31 * result + ordinal
        result = 31 * result + sourceUrl.hashCode()
        result = 31 * result + sourceDate.hashCode()
        result = 31 * result + sourceSha256.hashCode()
        result = 31 * result + (embeddingModel?.hashCode() ?: 0)
        result = 31 * result + (embedding?.contentHashCode() ?: 0)
        return result
    }
}

/**
 * Indicates which retrieval path produced a [RagSearchResult].
 */
enum class RetrievalMode {
    /** Combined FTS5 BM25 + E5 vector similarity via reciprocal rank fusion. */
    HYBRID,

    /** FTS5 fallback used when the embeddings pack or matching vectors are absent. */
    FTS5_ONLY,
}

/**
 * Single ranked chunk returned by [HybridRagRetriever].
 */
data class RagSearchHit(
    val chunk: RagChunk,
    val score: Double,
    val ftsRank: Int? = null,
    val vectorRank: Int? = null,
    val cosineSimilarity: Double? = null,
)

/**
 * Ranked retrieval output along with the active [RetrievalMode].
 */
data class RagSearchResult(
    val hits: List<RagSearchHit>,
    val mode: RetrievalMode,
)
