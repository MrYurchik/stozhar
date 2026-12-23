package ua.stozhar.core.sources

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.stozhar.core.model.DataSource
import ua.stozhar.core.model.PackType
import ua.stozhar.core.model.SourceType
import ua.stozhar.core.model.UpdateSignal
import java.time.Instant

class OverpassAdapterTest {
    private lateinit var server: MockWebServer

    private val client = OkHttpClient()

    private val delays = mutableListOf<Long>()

    private lateinit var adapter: OverpassAdapter

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        delays.clear()
        adapter =
            OverpassAdapter(
                client = client,
                userAgent = USER_AGENT,
                maxAttemptsPerEndpoint = 2,
                initialBackoffMillis = 10L,
                sleeper = { backoff -> delays += backoff },
            )
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun entry(vararg paths: String = arrayOf("/primary", "/fallback")): OverpassEntry {
        val endpoints = paths.map { path -> server.url(path).toString() }
        return OverpassEntry(
            id = SOURCE_ID,
            packId = "poi-overpass",
            packType = PackType.POI,
            dataSource =
                DataSource(
                    id = SOURCE_ID,
                    type = SourceType.OVERPASS,
                    updateSignal = UpdateSignal.QUERY_DATE,
                    url = endpoints.first(),
                    license = "ODbL 1.0",
                    attribution = "OpenStreetMap contributors",
                ),
            endpoints = endpoints,
            probeQuery = PROBE_QUERY,
        )
    }

    private fun enqueueOk(timestamp: String = "2026-12-23T18:04:37Z") {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .setHeader("Content-Type", "application/json")
                .body(
                    """
                    {
                      "version": 0.6,
                      "generator": "Overpass API",
                      "osm3s": {
                        "timestamp_osm_base": "$timestamp",
                        "copyright": "The data included in this document is from www.openstreetmap.org."
                      },
                      "elements": []
                    }
                    """.trimIndent(),
                ).build(),
        )
    }

    @Test
    fun `posts the probe query and returns the data timestamp as version`() {
        enqueueOk()

        val result = runBlocking { adapter.check(entry("/only")) }

        assertEquals("2026-12-23T18:04:37Z", result.version.value)
        assertEquals(Instant.parse("2026-12-23T18:04:37Z"), result.version.publishedAt)
        assertEquals(null, result.version.sizeBytes)
        assertEquals(null, result.version.sha256)
        assertEquals(server.url("/only").toString(), result.url)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/only", request.url.encodedPath)
        assertEquals(USER_AGENT, request.headers["User-Agent"])
        assertTrue(request.headers["Content-Type"]!!.startsWith("application/x-www-form-urlencoded"))
        val body = request.body?.utf8().orEmpty()
        assertTrue(body.startsWith("data="))
        assertTrue(body.contains("amenity"))
        assertTrue(body.contains("hospital"))
    }

    @Test
    fun `retries with backoff and fails over to the next endpoint`() {
        server.enqueue(MockResponse.Builder().code(502).build())
        server.enqueue(MockResponse.Builder().code(502).build())
        enqueueOk()

        val result = runBlocking { adapter.check(entry()) }

        assertEquals("2026-12-23T18:04:37Z", result.version.value)
        assertEquals(server.url("/fallback").toString(), result.url)
        assertEquals(listOf(10L), delays)
        assertEquals(3, server.requestCount)
        assertEquals("/primary", server.takeRequest().url.encodedPath)
        assertEquals("/primary", server.takeRequest().url.encodedPath)
        assertEquals("/fallback", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `retries when the same endpoint answers valid data after a bad payload`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .body("<html>proxy error</html>")
                .build(),
        )
        enqueueOk(timestamp = "2026-12-22T21:21:12Z")

        val result = runBlocking { adapter.check(entry("/only")) }

        assertEquals("2026-12-22T21:21:12Z", result.version.value)
        assertEquals(listOf(10L), delays)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `skips retries for a permanent client error and tries the next endpoint`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(400)
                .body("bad query")
                .build(),
        )
        enqueueOk()

        val result = runBlocking { adapter.check(entry()) }

        assertEquals(server.url("/fallback").toString(), result.url)
        assertTrue(delays.isEmpty())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `fails when every endpoint fails`() {
        server.enqueue(MockResponse.Builder().code(503).build())
        server.enqueue(MockResponse.Builder().code(503).build())
        server.enqueue(MockResponse.Builder().code(429).build())
        server.enqueue(MockResponse.Builder().code(429).build())

        val error =
            assertThrows(SourceCheckException::class.java) {
                runBlocking { adapter.check(entry()) }
            }

        assertEquals(SOURCE_ID, error.sourceId)
        assertTrue(error.message!!.contains("No Overpass endpoint"))
        assertEquals(listOf(10L, 10L), delays)
        assertEquals(4, server.requestCount)
    }

    @Test
    fun `reports the remark of a failed query`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .body("""{"remark": "runtime error: open64"}""")
                .build(),
        )
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .body("""{"remark": "runtime error: open64"}""")
                .build(),
        )

        val error =
            assertThrows(SourceCheckException::class.java) {
                runBlocking { adapter.check(entry("/only")) }
            }

        assertTrue(error.message!!.contains("runtime error: open64"))
    }

    @Test
    fun `rejects a data timestamp that is not an instant`() {
        enqueueOk(timestamp = "not-a-date")
        enqueueOk(timestamp = "not-a-date")

        val error =
            assertThrows(SourceCheckException::class.java) {
                runBlocking { adapter.check(entry("/only")) }
            }

        assertTrue(error.message!!.contains("invalid timestamp"))
    }

    private companion object {
        const val SOURCE_ID = "overpass-poi"
        const val USER_AGENT = "Stozhar/0.1.0 (Android)"
        const val PROBE_QUERY =
            """[out:json][timeout:25];node(50.45,30.45,50.50,30.55)""" +
                """["amenity"="hospital"];out center 1;"""
    }
}
