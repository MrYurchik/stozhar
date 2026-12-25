package ua.stozhar.core.rag

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Vector serialization and similarity math for `multilingual-e5-small`
 * embeddings stored as little-endian IEEE 754 float32 blobs.
 */
object EmbeddingVector {
    /** Pinned Hugging Face model identifier used for precomputed guide vectors. */
    const val DEFAULT_MODEL_ID = "intfloat/multilingual-e5-small"

    /** Output embedding dimension of `multilingual-e5-small`. */
    const val DEFAULT_DIMENSION = 384

    /** Required E5 prefix for search queries. */
    const val QUERY_PREFIX = "query: "

    /** Required E5 prefix for indexed passages/chunks. */
    const val PASSAGE_PREFIX = "passage: "

    private const val FLOAT_BYTES = 4

    /** Encodes [vector] as little-endian IEEE 754 float32 bytes. */
    fun toBytes(vector: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(vector.size * FLOAT_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        for (value in vector) {
            buffer.putFloat(value)
        }
        return buffer.array()
    }

    /** Decodes little-endian IEEE 754 float32 [bytes] into a [FloatArray]. */
    fun fromBytes(bytes: ByteArray): FloatArray {
        require(bytes.size % FLOAT_BYTES == 0) {
            "Embedding byte length must be a multiple of $FLOAT_BYTES, got ${bytes.size}"
        }
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(bytes.size / FLOAT_BYTES) { buffer.getFloat() }
    }

    /**
     * Returns a unit-length copy of [vector], or a zero vector when the L2
     * norm is zero.
     */
    fun l2Normalize(vector: FloatArray): FloatArray {
        var sumSquares = 0.0
        for (value in vector) {
            sumSquares += value.toDouble() * value.toDouble()
        }
        val norm = sqrt(sumSquares)
        if (norm == 0.0) return FloatArray(vector.size)
        return FloatArray(vector.size) { index -> (vector[index] / norm).toFloat() }
    }

    /**
     * Returns the cosine similarity between [left] and [right] in `[-1.0, 1.0]`,
     * or `0.0` when either vector has zero norm.
     */
    fun cosineSimilarity(
        left: FloatArray,
        right: FloatArray,
    ): Double {
        require(left.size == right.size) {
            "Vector dimension mismatch: ${left.size} vs ${right.size}"
        }
        var dot = 0.0
        var leftNormSq = 0.0
        var rightNormSq = 0.0
        for (index in left.indices) {
            val a = left[index].toDouble()
            val b = right[index].toDouble()
            dot += a * b
            leftNormSq += a * a
            rightNormSq += b * b
        }
        val denom = sqrt(leftNormSq) * sqrt(rightNormSq)
        if (denom == 0.0) return 0.0
        return dot / denom
    }
}
