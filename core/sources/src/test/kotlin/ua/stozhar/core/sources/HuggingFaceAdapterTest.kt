package ua.stozhar.core.sources

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.stozhar.core.model.DataSource
import ua.stozhar.core.model.PackType
import ua.stozhar.core.model.SourceType
import ua.stozhar.core.model.UpdateSignal
import java.time.Instant

class HuggingFaceAdapterTest {
    private lateinit var server: MockWebServer

    private val client = OkHttpClient()

    private lateinit var adapter: HuggingFaceAdapter

    private val commitSha = "90862c4b9d2787eaed51d12237eafdfe7c5f6077"

    private val fileSha256 = "061b54daade076b5d3362dac252678d17da8c68f07560be70818cace6590cb1a"

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        adapter = HuggingFaceAdapter(client, USER_AGENT, server.url("/"))
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun entry(
        repoId: String = "Qwen/Qwen3-1.7B-GGUF",
        revision: String = commitSha,
        fileName: String = "Qwen3-1.7B-Q8_0.gguf",
    ): HuggingFaceEntry {
        val resolvedUrl = "https://huggingface.co/$repoId/resolve/$revision/$fileName"
        return HuggingFaceEntry(
            id = SOURCE_ID,
            packId = "ai-model-qwen3-1-7b-q8",
            packType = PackType.AI_MODEL,
            dataSource =
                DataSource(
                    id = SOURCE_ID,
                    type = SourceType.HUGGING_FACE,
                    updateSignal = UpdateSignal.REVISION_SHA256,
                    url = resolvedUrl,
                    license = "Apache-2.0",
                    attribution = "Qwen team (Qwen3)",
                ),
            repoId = repoId,
            revision = revision,
            fileName = fileName,
            expectedSizeBytes = 1834426016L,
        )
    }

    private fun enqueueMetadata(
        sha: String = commitSha,
        lastModified: String = "2025-05-09T07:16:01.000Z",
    ) {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .body(
                    """
                    {
                      "id": "Qwen/Qwen3-1.7B-GGUF",
                      "sha": "$sha",
                      "lastModified": "$lastModified",
                      "gated": false,
                      "tags": ["gguf"]
                    }
                    """.trimIndent(),
                ).build(),
        )
    }

    private fun enqueueTree(body: String) {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .body(body)
                .build(),
        )
    }

    @Test
    fun `resolves the revision and returns commit version size and checksum`() {
        enqueueMetadata()
        enqueueTree(
            """
            [
              {"type": "file", "path": "LICENSE", "size": 11544},
              {"type": "file", "path": "Qwen3-1.7B-Q8_0.gguf", "size": 1834426016,
               "lfs": {"oid": "$fileSha256", "size": 1834426016, "pointerSize": 135}}
            ]
            """.trimIndent(),
        )

        val result = runBlocking { adapter.check(entry()) }

        assertEquals(commitSha, result.version.value)
        assertEquals(1834426016L, result.version.sizeBytes)
        assertEquals(fileSha256, result.version.sha256)
        assertEquals(Instant.parse("2025-05-09T07:16:01Z"), result.version.publishedAt)
        assertEquals(
            server.url("/Qwen/Qwen3-1.7B-GGUF/resolve/$commitSha/Qwen3-1.7B-Q8_0.gguf").toString(),
            result.url,
        )
        assertEquals("Qwen3-1.7B-Q8_0.gguf", result.fileName)

        val metadataRequest = server.takeRequest()
        assertEquals("GET", metadataRequest.method)
        assertEquals(
            "/api/models/Qwen/Qwen3-1.7B-GGUF/revision/$commitSha",
            metadataRequest.url.encodedPath,
        )
        assertEquals(USER_AGENT, metadataRequest.headers["User-Agent"])

        val treeRequest = server.takeRequest()
        assertEquals("/api/models/Qwen/Qwen3-1.7B-GGUF/tree/$commitSha", treeRequest.url.encodedPath)
    }

    @Test
    fun `resolves a branch name to the commit sha`() {
        enqueueMetadata()
        enqueueTree(
            """
            [{"type": "file", "path": "Qwen3-1.7B-Q8_0.gguf", "size": 1834426016,
              "lfs": {"oid": "$fileSha256", "size": 1834426016}}]
            """.trimIndent(),
        )

        val result = runBlocking { adapter.check(entry(revision = "main")) }

        assertEquals(commitSha, result.version.value)
        assertEquals(
            "/api/models/Qwen/Qwen3-1.7B-GGUF/revision/main",
            server.takeRequest().url.encodedPath,
        )
        assertEquals(
            "/api/models/Qwen/Qwen3-1.7B-GGUF/tree/$commitSha",
            server.takeRequest().url.encodedPath,
        )
        assertTrue(result.url!!.endsWith("/resolve/$commitSha/Qwen3-1.7B-Q8_0.gguf"))
    }

    @Test
    fun `normalizes an uppercase lfs oid`() {
        enqueueMetadata()
        enqueueTree(
            """
            [{"type": "file", "path": "Qwen3-1.7B-Q8_0.gguf", "size": 1834426016,
              "lfs": {"oid": "${fileSha256.uppercase()}", "size": 1834426016}}]
            """.trimIndent(),
        )

        val result = runBlocking { adapter.check(entry()) }

        assertEquals(fileSha256, result.version.sha256)
    }

    @Test
    fun `reports only the size for a non-lfs file`() {
        enqueueMetadata()
        enqueueTree("""[{"type": "file", "path": "Qwen3-1.7B-Q8_0.gguf", "size": 1874}]""")

        val result = runBlocking { adapter.check(entry()) }

        assertEquals(1874L, result.version.sizeBytes)
        assertNull(result.version.sha256)
        assertEquals(commitSha, result.version.value)
    }

    @Test
    fun `fails when the repository is gated for anonymous clients`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(401)
                .body("""{"error":"Gated repo"}""")
                .build(),
        )

        val error =
            assertThrows(SourceCheckException::class.java) {
                runBlocking { adapter.check(entry()) }
            }

        assertEquals(SOURCE_ID, error.sourceId)
        assertTrue(error.message!!.contains("HTTP 401"))
    }

    @Test
    fun `fails when the file is missing from the revision`() {
        enqueueMetadata()
        enqueueTree("""[{"type": "file", "path": "README.md", "size": 6235}]""")

        val error =
            assertThrows(SourceCheckException::class.java) {
                runBlocking { adapter.check(entry()) }
            }

        assertTrue(error.message!!.contains("has no file 'Qwen3-1.7B-Q8_0.gguf'"))
    }

    @Test
    fun `ignores directory entries`() {
        enqueueMetadata()
        enqueueTree(
            """
            [
              {"type": "directory", "path": "Qwen3-1.7B-Q8_0.gguf"},
              {"type": "file", "path": "Qwen3-1.7B-Q8_0.gguf", "size": 42}
            ]
            """.trimIndent(),
        )

        val result = runBlocking { adapter.check(entry()) }

        assertEquals(42L, result.version.sizeBytes)
    }

    @Test
    fun `fails on malformed metadata`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .body("not json")
                .build(),
        )

        val error =
            assertThrows(SourceCheckException::class.java) {
                runBlocking { adapter.check(entry()) }
            }

        assertTrue(error.message!!.contains("Malformed"))
    }

    @Test
    fun `fails on an empty revision sha`() {
        enqueueMetadata(sha = " ")

        assertThrows(SourceCheckException::class.java) { runBlocking { adapter.check(entry()) } }
    }

    private companion object {
        const val SOURCE_ID = "huggingface-qwen3-1-7b-q8"
        const val USER_AGENT = "Stozhar/0.1.0 (Android)"
    }
}
