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
import ua.stozhar.core.model.PackVersion
import ua.stozhar.core.model.SourceType
import ua.stozhar.core.model.UpdateSignal
import java.time.Instant

class HttpFileSourceAdapterTest {
    private lateinit var server: MockWebServer

    private val client = OkHttpClient()

    private val adapter = HttpFileSourceAdapter(client, USER_AGENT)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun entry(
        signal: UpdateSignal = UpdateSignal.HTTP_ETAG,
        path: String = "/maps/v5/europe/ukraine.map",
        mirrors: List<String> = emptyList(),
        fileName: String? = "ukraine.map",
    ): HttpFileEntry =
        HttpFileEntry(
            id = SOURCE_ID,
            packId = "map-ukraine",
            packType = PackType.MAP,
            dataSource =
                DataSource(
                    id = SOURCE_ID,
                    type = SourceType.HTTP_FILE,
                    updateSignal = signal,
                    url = server.url(path).toString(),
                    license = "ODbL 1.0",
                    attribution = "OpenStreetMap contributors",
                ),
            fileName = fileName,
            expectedSizeBytes = 873985569L,
            mirrors = mirrors,
        )

    @Test
    fun `returns etag version published date and size from HEAD`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .setHeader("ETag", "\"3417f621-65c30ce9c8d16\"")
                .setHeader("Last-Modified", "Thu, 24 Sep 2026 01:49:14 GMT")
                .setHeader("Content-Length", "873985569")
                .build(),
        )

        val result = runBlocking { adapter.check(entry()) }

        assertEquals("3417f621-65c30ce9c8d16", result.version.value)
        assertEquals(873985569L, result.version.sizeBytes)
        assertEquals(Instant.parse("2026-09-24T01:49:14Z"), result.version.publishedAt)
        assertNull(result.version.sha256)
        assertEquals(server.url("/maps/v5/europe/ukraine.map").toString(), result.url)
        assertEquals("ukraine.map", result.fileName)

        val request = server.takeRequest()
        assertEquals("HEAD", request.method)
        assertEquals(USER_AGENT, request.headers["User-Agent"])
    }

    @Test
    fun `normalizes weak etags when the update signal is etag`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .setHeader("ETag", "W/\"weak-map-tag\"")
                .setHeader("Content-Length", "2048")
                .build(),
        )

        val result = runBlocking { adapter.check(entry()) }

        assertEquals("weak-map-tag", result.version.value)
        assertEquals(2048L, result.version.sizeBytes)
        assertNull(result.version.publishedAt)
    }

    @Test
    fun `uses last-modified token when the update signal requires it`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .setHeader("ETag", "\"ignored-etag\"")
                .setHeader("Last-Modified", "Wed, 23 Dec 2026 01:03:01 GMT")
                .setHeader("Content-Length", "22923326")
                .build(),
        )

        val result =
            runBlocking {
                adapter.check(entry(signal = UpdateSignal.HTTP_LAST_MODIFIED, path = "/E30_N50.rd5"))
            }

        assertEquals("Wed, 23 Dec 2026 01:03:01 GMT", result.version.value)
        assertEquals(Instant.parse("2026-12-23T01:03:01Z"), result.version.publishedAt)
        assertEquals(22923326L, result.version.sizeBytes)
    }

    @Test
    fun `falls back to last-modified when etag is absent`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .setHeader("Last-Modified", "Wed, 23 Dec 2026 02:56:24 GMT")
                .setHeader("Content-Length", "2397717")
                .build(),
        )

        val result = runBlocking { adapter.check(entry()) }

        assertEquals("Wed, 23 Dec 2026 02:56:24 GMT", result.version.value)
        assertEquals(Instant.parse("2026-12-23T02:56:24Z"), result.version.publishedAt)
        assertEquals(2397717L, result.version.sizeBytes)
    }

    @Test
    fun `ignores malformed last-modified dates`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .setHeader("ETag", "\"tag\"")
                .setHeader("Last-Modified", "not-a-date")
                .setHeader("Content-Length", "10")
                .build(),
        )

        val result = runBlocking { adapter.check(entry()) }

        assertEquals("tag", result.version.value)
        assertNull(result.version.publishedAt)
        assertEquals(10L, result.version.sizeBytes)
    }

    @Test
    fun `reports missing validators as a source check failure`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .setHeader("Content-Length", "10")
                .build(),
        )

        val error = assertThrows(SourceCheckException::class.java) { runBlocking { adapter.check(entry()) } }

        assertEquals(SOURCE_ID, error.sourceId)
        assertTrue(error.message!!.contains("neither ETag nor Last-Modified"))
    }

    @Test
    fun `sends if-none-match and returns the installed version on 304`() {
        val installed =
            PackVersion(
                value = "3417f621-65c30ce9c8d16",
                publishedAt = Instant.parse("2026-09-24T01:49:14Z"),
                sizeBytes = 873985569L,
            )
        server.enqueue(
            MockResponse
                .Builder()
                .code(304)
                .setHeader("ETag", "\"3417f621-65c30ce9c8d16\"")
                .build(),
        )

        val result = runBlocking { adapter.check(entry(), installed) }

        assertEquals(installed, result.version)
        val request = server.takeRequest()
        assertEquals("\"3417f621-65c30ce9c8d16\"", request.headers["If-None-Match"])
    }

    @Test
    fun `rejects 304 when no installed version is supplied`() {
        server.enqueue(MockResponse.Builder().code(304).build())

        assertThrows(SourceCheckException::class.java) { runBlocking { adapter.check(entry()) } }
    }

    @Test
    fun `sends if-modified-since for the last-modified signal`() {
        val installed =
            PackVersion(
                value = "Wed, 23 Dec 2026 01:03:01 GMT",
                publishedAt = Instant.parse("2026-12-23T01:03:01Z"),
                sizeBytes = 22923326L,
            )
        server.enqueue(
            MockResponse
                .Builder()
                .code(304)
                .setHeader("Last-Modified", "Wed, 23 Dec 2026 01:03:01 GMT")
                .build(),
        )

        val result =
            runBlocking {
                adapter.check(
                    entry(signal = UpdateSignal.HTTP_LAST_MODIFIED, path = "/E30_N50.rd5"),
                    installed,
                )
            }

        assertEquals(installed, result.version)
        val request = server.takeRequest()
        assertEquals("Wed, 23 Dec 2026 01:03:01 GMT", request.headers["If-Modified-Since"])
    }

    @Test
    fun `fails over to a mirror when the primary url fails`() {
        val mirrorPath = "/mirror/maps/v5/europe/ukraine.map"
        server.enqueue(MockResponse.Builder().code(503).build())
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .setHeader("ETag", "\"mirror-tag\"")
                .setHeader("Content-Length", "873985569")
                .build(),
        )

        val result =
            runBlocking {
                adapter.check(entry(mirrors = listOf(server.url(mirrorPath).toString())))
            }

        assertEquals("mirror-tag", result.version.value)
        assertEquals(server.url(mirrorPath).toString(), result.url)
        assertEquals("/maps/v5/europe/ukraine.map", server.takeRequest().url.encodedPath)
        assertEquals(mirrorPath, server.takeRequest().url.encodedPath)
    }

    @Test
    fun `falls back to a range GET when HEAD is not allowed`() {
        server.enqueue(MockResponse.Builder().code(405).build())
        server.enqueue(
            MockResponse
                .Builder()
                .code(206)
                .setHeader("ETag", "\"range-tag\"")
                .setHeader("Content-Range", "bytes 0-0/501961543")
                .body("x")
                .build(),
        )

        val result = runBlocking { adapter.check(entry(path = "/segments/E30_N50.rd5")) }

        assertEquals("range-tag", result.version.value)
        assertEquals(501961543L, result.version.sizeBytes)
        assertEquals("HEAD", server.takeRequest().method)
        val rangeRequest = server.takeRequest()
        assertEquals("GET", rangeRequest.method)
        assertEquals("bytes=0-0", rangeRequest.headers["Range"])
    }

    @Test
    fun `throws when every url fails`() {
        server.enqueue(MockResponse.Builder().code(404).build())
        server.enqueue(MockResponse.Builder().code(500).build())

        val error =
            assertThrows(SourceCheckException::class.java) {
                runBlocking {
                    adapter.check(entry(mirrors = listOf(server.url("/mirror").toString())))
                }
            }

        assertEquals(SOURCE_ID, error.sourceId)
        assertTrue(error.message!!.contains("could be checked"))
    }

    @Test
    fun `normalizes etags and parses http dates`() {
        assertEquals("abc", normalizeEtag("\"abc\""))
        assertEquals("abc", normalizeEtag("W/\"abc\""))
        assertEquals("abc", normalizeEtag("  abc  "))
        assertNull(normalizeEtag("\"\""))
        assertEquals(
            Instant.parse("2026-12-23T01:03:01Z"),
            parseHttpDate("Wed, 23 Dec 2026 01:03:01 GMT"),
        )
        assertNull(parseHttpDate("yesterday"))
    }

    private companion object {
        const val SOURCE_ID = "mapsforge-map-ukraine"
        const val USER_AGENT = "Stozhar/0.1.0 (Android)"
    }
}
