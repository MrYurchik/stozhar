package ua.stozhar.core.rag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GuideDomain
import java.io.File
import kotlin.math.sqrt

class GuideEmbeddingsBundleTest {
    @Test
    fun committedPrecomputedBundleMatchesRealGuidesVerbatim() {
        val repoRoot = findRepoRoot()
        val ragDir = File(repoRoot, "content/rag")
        val guidesDir = File(repoRoot, "content/guides/guides")
        val manifestJson = File(ragDir, "guide_embeddings.json").readText(Charsets.UTF_8)
        val binaryBytes = File(ragDir, "guide_embeddings.bin").readBytes()

        val bundle = GuideEmbeddingsBundle.load(manifestJson, binaryBytes)
        assertEquals(EmbeddingVector.DEFAULT_MODEL_ID, bundle.modelId)
        assertEquals(EmbeddingVector.DEFAULT_DIMENSION, bundle.dimension)

        val guideFiles = guidesDir.listFiles { file -> file.extension == "md" }!!.sortedBy { it.name }
        assertEquals(7, guideFiles.size)

        val allChunks =
            guideFiles.flatMap { file ->
                val raw = file.readText(Charsets.UTF_8)
                val meta = parseSimpleFrontmatter(raw)
                val doc =
                    RagSourceDocument(
                        id = meta["id"] ?: file.nameWithoutExtension,
                        title = meta["title"] ?: file.nameWithoutExtension,
                        domain = GuideDomain.fromKey(meta["domain"] ?: "general") ?: GuideDomain.GENERAL,
                        critical = meta["critical"].equals("true", ignoreCase = true),
                        sourceUrl = meta["source_url"].orEmpty(),
                        sourceDate = meta["source_date"].orEmpty(),
                        sourceSha256 = meta["source_sha256"].orEmpty(),
                        bodyMarkdown = raw,
                    )
                MarkdownHeadingChunker.chunk(doc)
            }

        assertEquals(allChunks.size, bundle.vectors.size)
        for (chunk in allChunks) {
            val vec = bundle.vectorFor(chunk)
            assertNotNull("Expected matching precomputed vector for ${chunk.id}", vec)
            assertEquals(EmbeddingVector.DEFAULT_DIMENSION, vec!!.size)
            val norm = sqrt(vec.sumOf { it.toDouble() * it.toDouble() })
            assertTrue("Expected L2-normalized vector for ${chunk.id}, got $norm", norm in 0.99..1.01)
        }

        // Mutating one word must invalidate the hash match so stale vectors are never used.
        val tampered = allChunks.first().copy(content = allChunks.first().content + " extra")
        assertNull(bundle.vectorFor(tampered))
    }

    @Test
    fun floatVectorByteRoundTripPreservesValues() {
        val original = floatArrayOf(0.5f, -0.25f, 0.0f, 1.0f)
        val decoded = EmbeddingVector.fromBytes(EmbeddingVector.toBytes(original))
        assertEquals(original.size, decoded.size)
        for (index in original.indices) {
            assertEquals(original[index], decoded[index], 1e-6f)
        }
    }

    private fun findRepoRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            if (File(dir, "content/rag/guide_embeddings.json").isFile) return dir
            dir = dir.parentFile
        }
        error("Could not locate repository root containing content/rag/guide_embeddings.json")
    }

    private fun parseSimpleFrontmatter(raw: String): Map<String, String> {
        val lines = raw.replace("\r\n", "\n").replace("\r", "\n").split('\n')
        val end =
            if (lines.firstOrNull()?.trim() == "---") {
                lines.drop(1).indexOfFirst { it.trim() == "---" }
            } else {
                -1
            }
        if (end < 0) return emptyMap()
        val map = mutableMapOf<String, String>()
        for (line in lines.subList(1, end + 1)) {
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            val key = line.substring(0, idx).trim()
            var value = line.substring(idx + 1).trim()
            if (isWrappedInQuotes(value)) {
                value = value.substring(1, value.length - 1)
            }
            map[key] = value
        }
        return map
    }

    private fun isWrappedInQuotes(value: String): Boolean {
        if (value.length < 2) return false
        val first = value.first()
        val quoteMatch = first == '"' || first == '\''
        return quoteMatch && value.last() == first
    }
}
