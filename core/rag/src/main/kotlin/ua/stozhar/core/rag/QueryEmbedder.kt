package ua.stozhar.core.rag

import java.io.File

/**
 * Computes query embeddings for hybrid RAG search when the optional embeddings
 * pack is installed on the device.
 */
interface QueryEmbedder {
    /** Model identifier that must match the precomputed chunk vectors. */
    val modelId: String

    /** Expected embedding vector dimension. */
    val dimension: Int

    /** True only when the local embeddings model pack is installed and ready. */
    val isAvailable: Boolean

    /**
     * Returns an L2-normalized embedding for [query], or `null` when the
     * embeddings pack is unavailable or inference cannot run.
     */
    suspend fun embedQuery(query: String): FloatArray?
}

/**
 * Default [QueryEmbedder] used when no embeddings pack is installed.
 *
 * Causes [HybridRagRetriever] to fall back cleanly to FTS5-only retrieval.
 */
object UnavailableQueryEmbedder : QueryEmbedder {
    override val modelId: String = EmbeddingVector.DEFAULT_MODEL_ID
    override val dimension: Int = EmbeddingVector.DEFAULT_DIMENSION
    override val isAvailable: Boolean = false

    override suspend fun embedQuery(query: String): FloatArray? = null
}

/**
 * Checks whether the optional downloadable embeddings pack is present on disk.
 *
 * The pack is downloaded separately alongside the local AI model; the base APK
 * ships only the small precomputed guide vectors.
 */
object EmbeddingsPackLocator {
    /** Default file name of the ONNX model inside the embeddings pack directory. */
    const val MODEL_FILE_NAME = "model.onnx"

    /** Default file name of the tokenizer inside the embeddings pack directory. */
    const val TOKENIZER_FILE_NAME = "tokenizer.json"

    /** Returns `true` when [packDir] contains both a non-empty model and tokenizer. */
    fun isPackInstalled(packDir: File?): Boolean {
        if (packDir == null || !packDir.isDirectory) return false
        val model = File(packDir, MODEL_FILE_NAME)
        val tokenizer = File(packDir, TOKENIZER_FILE_NAME)
        return model.isFile && model.length() > 0L && tokenizer.isFile && tokenizer.length() > 0L
    }
}
