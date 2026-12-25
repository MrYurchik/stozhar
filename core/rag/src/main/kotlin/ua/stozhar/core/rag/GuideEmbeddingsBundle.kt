package ua.stozhar.core.rag

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Metadata manifest paired with the precomputed binary vector bundle
 * (`assets/rag/guide_embeddings.json` + `assets/rag/guide_embeddings.bin`).
 */
@Serializable
data class EmbeddingsBundleManifest(
    val formatVersion: Int,
    val modelId: String,
    val dimension: Int,
    val queryPrefix: String,
    val passagePrefix: String,
    val binaryFile: String,
    val binarySha256: String,
    val chunkCount: Int,
    val chunks: List<EmbeddedChunkMeta>,
)

/** Per-chunk provenance entry inside [EmbeddingsBundleManifest]. */
@Serializable
data class EmbeddedChunkMeta(
    val id: String,
    val sourceId: String,
    val ordinal: Int,
    val contentSha256: String,
)

/**
 * Loaded precomputed guide embeddings keyed by chunk ID.
 *
 * Each entry verifies that the chunk's canonical passage text SHA-256 matches
 * the hash recorded when the vector was computed at build time.
 */
data class GuideEmbeddingsBundle(
    val modelId: String,
    val dimension: Int,
    val vectors: Map<String, FloatArray>,
    val contentHashes: Map<String, String>,
) {
    /**
     * Returns the precomputed vector for [chunk] only when its canonical
     * passage text hash matches the manifest hash.
     */
    fun vectorFor(chunk: RagChunk): FloatArray? {
        val expectedHash = contentHashes[chunk.id]
        val matches = expectedHash != null && MarkdownHeadingChunker.sha256Hex(chunk.passageText()) == expectedHash
        return if (matches) vectors[chunk.id] else null
    }

    companion object {
        /** ASCII magic header for the compact little-endian binary bundle. */
        val MAGIC: ByteArray = byteArrayOf('S'.code.toByte(), 'R'.code.toByte(), 'A'.code.toByte(), 'G'.code.toByte())

        /** Supported binary bundle format version. */
        const val FORMAT_VERSION = 1

        private const val FLOAT_BYTES = 4
        private const val HEADER_BYTES = 4 + 2 + 4 + 4
        private val json = Json { ignoreUnknownKeys = true }

        /** Parses [manifestJson] and [binaryBytes] into a validated bundle. */
        fun load(
            manifestJson: String,
            binaryBytes: ByteArray,
        ): GuideEmbeddingsBundle {
            val manifest = json.decodeFromString<EmbeddingsBundleManifest>(manifestJson)
            require(manifest.formatVersion == FORMAT_VERSION) {
                "Unsupported embeddings manifest version: ${manifest.formatVersion}"
            }
            val actualSha = sha256Bytes(binaryBytes)
            require(actualSha == manifest.binarySha256) {
                "Embeddings binary SHA-256 mismatch: expected ${manifest.binarySha256}, got $actualSha"
            }
            val vectors = readBinary(ByteArrayInputStream(binaryBytes))
            require(vectors.dimension == manifest.dimension) {
                "Embeddings dimension mismatch: manifest=${manifest.dimension}, binary=${vectors.dimension}"
            }
            require(vectors.map.size == manifest.chunkCount) {
                "Embeddings count mismatch: manifest=${manifest.chunkCount}, binary=${vectors.map.size}"
            }
            val hashes = manifest.chunks.associate { it.id to it.contentSha256 }
            return GuideEmbeddingsBundle(
                modelId = manifest.modelId,
                dimension = manifest.dimension,
                vectors = vectors.map,
                contentHashes = hashes,
            )
        }

        /** Parses a raw `SRAG` v1 binary stream into chunk ID -> float32 vector. */
        fun readBinary(input: InputStream): BinaryVectors {
            val stream = DataInputStream(input)
            val header = ByteArray(HEADER_BYTES)
            stream.readFully(header)
            val magic = header.copyOfRange(0, MAGIC.size)
            require(magic.contentEquals(MAGIC)) { "Invalid SRAG magic header" }
            val headerBuffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            headerBuffer.position(MAGIC.size)
            val version = headerBuffer.short.toInt() and UNSIGNED_SHORT_MASK
            require(version == FORMAT_VERSION) { "Unsupported SRAG version: $version" }
            val dimension = headerBuffer.int
            val count = headerBuffer.int
            require(dimension > 0) { "SRAG dimension must be positive, got $dimension" }
            require(count >= 0) { "SRAG count must be non-negative, got $count" }

            val map = LinkedHashMap<String, FloatArray>(count)
            repeat(count) {
                val lenBytes = ByteArray(2)
                stream.readFully(lenBytes)
                val idLength =
                    ByteBuffer
                        .wrap(lenBytes)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .short
                        .toInt() and UNSIGNED_SHORT_MASK
                val idBytes = ByteArray(idLength)
                stream.readFully(idBytes)
                val id = String(idBytes, Charsets.UTF_8)
                val vecBytes = ByteArray(dimension * FLOAT_BYTES)
                stream.readFully(vecBytes)
                map[id] = EmbeddingVector.fromBytes(vecBytes)
            }
            return BinaryVectors(dimension = dimension, map = map)
        }

        private fun sha256Bytes(bytes: ByteArray): String {
            val digest =
                java.security.MessageDigest
                    .getInstance("SHA-256")
                    .digest(bytes)
            return buildString(digest.size * 2) {
                for (byte in digest) {
                    append(HEX_CHARS[(byte.toInt() shr NIBBLE_SHIFT) and NIBBLE_MASK])
                    append(HEX_CHARS[byte.toInt() and NIBBLE_MASK])
                }
            }
        }

        private const val HEX_CHARS = "0123456789abcdef"
        private const val UNSIGNED_SHORT_MASK = 0xFFFF
        private const val NIBBLE_SHIFT = 4
        private const val NIBBLE_MASK = 0x0F
    }

    data class BinaryVectors(
        val dimension: Int,
        val map: Map<String, FloatArray>,
    )
}
