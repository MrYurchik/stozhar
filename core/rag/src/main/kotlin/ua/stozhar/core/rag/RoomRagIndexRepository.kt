package ua.stozhar.core.rag

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.stozhar.core.database.dao.RagChunkDao
import ua.stozhar.core.database.entity.RagChunkEntity
import ua.stozhar.core.database.search.RagChunkSearch
import ua.stozhar.core.model.GuideDomain

/**
 * Room-backed [RagIndexDataSource] and indexer synchronizing verified guides
 * into `rag_chunks` + `rag_chunks_fts` with optional precomputed vectors.
 */
class RoomRagIndexRepository(
    private val ragChunkDao: RagChunkDao,
) : RagIndexDataSource {
    /**
     * Chunks [documents], attaches matching precomputed vectors from [bundle]
     * when present, upserts the chunks into Room and removes stale rows.
     */
    suspend fun syncDocuments(
        documents: List<RagSourceDocument>,
        bundle: GuideEmbeddingsBundle? = null,
    ): Int =
        withContext(Dispatchers.IO) {
            val allChunks =
                documents.flatMap { document ->
                    MarkdownHeadingChunker.chunk(document).map { chunk ->
                        val vector = bundle?.vectorFor(chunk)
                        if (vector != null) {
                            chunk.copy(embeddingModel = bundle.modelId, embedding = vector)
                        } else {
                            chunk
                        }
                    }
                }
            val entities = allChunks.map { it.toEntity() }
            if (entities.isEmpty()) {
                ragChunkDao.deleteAll()
            } else {
                ragChunkDao.upsertAll(entities)
                ragChunkDao.deleteNotIn(entities.map { it.id })
            }
            entities.size
        }

    override suspend fun searchFts(
        query: String,
        domain: GuideDomain?,
        limit: Int,
    ): List<RagChunk> =
        withContext(Dispatchers.IO) {
            val sqlQuery =
                RagChunkSearch.queryAnyTerm(text = query, domain = domain, limit = limit)
                    ?: return@withContext emptyList()
            ragChunkDao.searchFts(sqlQuery).map { it.toModel() }
        }

    override suspend fun getEmbeddedChunks(
        domain: GuideDomain?,
        modelId: String,
    ): List<RagChunk> =
        withContext(Dispatchers.IO) {
            val rows = if (domain == null) ragChunkDao.getAll() else ragChunkDao.getByDomain(domain)
            rows
                .filter { it.embedding != null && it.embeddingModel == modelId }
                .map { it.toModel() }
        }

    /** Returns the number of chunks currently stored in the database. */
    suspend fun chunkCount(): Int = withContext(Dispatchers.IO) { ragChunkDao.count() }

    /** Returns the number of chunks carrying a vector for [modelId]. */
    suspend fun embeddedChunkCount(modelId: String = EmbeddingVector.DEFAULT_MODEL_ID): Int =
        withContext(Dispatchers.IO) { ragChunkDao.countWithEmbedding(modelId) }
}

/** Converts a domain [RagChunk] to its Room persistence entity. */
fun RagChunk.toEntity(): RagChunkEntity =
    RagChunkEntity(
        id = id,
        sourceId = sourceId,
        sourceTitle = sourceTitle,
        domain = domain,
        critical = critical,
        heading = heading,
        headingPath = headingPath,
        content = content,
        ordinal = ordinal,
        sourceUrl = sourceUrl,
        sourceDate = sourceDate,
        sourceSha256 = sourceSha256,
        embeddingModel = embeddingModel,
        embedding = embedding?.let(EmbeddingVector::toBytes),
    )

/** Converts a Room [RagChunkEntity] back to a domain [RagChunk]. */
fun RagChunkEntity.toModel(): RagChunk =
    RagChunk(
        id = id,
        sourceId = sourceId,
        sourceTitle = sourceTitle,
        domain = domain,
        critical = critical,
        heading = heading,
        headingPath = headingPath,
        content = content,
        ordinal = ordinal,
        sourceUrl = sourceUrl,
        sourceDate = sourceDate,
        sourceSha256 = sourceSha256,
        embeddingModel = embeddingModel,
        embedding = embedding?.let(EmbeddingVector::fromBytes),
    )
