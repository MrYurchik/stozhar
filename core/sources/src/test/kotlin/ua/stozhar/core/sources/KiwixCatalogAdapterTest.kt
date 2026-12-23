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

private data class CatalogFixture(
    val name: String,
    val flavour: String,
    val issued: String,
    val fileName: String,
    val length: Long,
)

class KiwixCatalogAdapterTest {
    private lateinit var server: MockWebServer

    private val client = OkHttpClient()

    private val adapter = KiwixCatalogAdapter(client, USER_AGENT)

    private val sha256 = "ea0f7733c20e23ec1238f2948e6d294d9926f4cacb84e182c83a0f3916663145"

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
        catalogName: String = "wikipedia_uk_top",
        flavour: String? = "mini",
        checksumSidecar: Boolean = true,
    ): KiwixEntry {
        val catalogUrl =
            server
                .url("/catalog/v2/entries?lang=ukr&category=wikipedia&count=-1")
                .toString()
        return KiwixEntry(
            id = SOURCE_ID,
            packId = "wikipedia-uk-top-mini",
            packType = PackType.WIKIPEDIA,
            dataSource =
                DataSource(
                    id = SOURCE_ID,
                    type = SourceType.KIWIX_CATALOG,
                    updateSignal = UpdateSignal.CATALOG_DATE,
                    url = catalogUrl,
                    license = "CC BY-SA 4.0",
                    attribution = "Wikipedia contributors",
                ),
            catalogName = catalogName,
            flavour = flavour,
            checksumSidecar = checksumSidecar,
        )
    }

    private fun feed(vararg entries: String): String =
        """
        <feed xmlns="http://www.w3.org/2005/Atom"
              xmlns:dc="http://purl.org/dc/terms/"
              xmlns:opds="https://specs.opds.io/opds-1.2">
          <title>Filtered Entries</title>
          <updated>2026-12-23T18:07:02Z</updated>
          <totalResults>${entries.size}</totalResults>
          ${entries.joinToString("\n")}
        </feed>
        """.trimIndent()

    private fun catalogEntry(fixture: CatalogFixture): String =
        """
        <entry>
          <id>urn:uuid:${fixture.fileName}</id>
          <title>Wikipedia</title>
          <updated>${fixture.issued}</updated>
          <name>${fixture.name}</name>
          <flavour>${fixture.flavour}</flavour>
          <author><name>Wikipedia</name></author>
          <dc:issued>${fixture.issued}</dc:issued>
          <link type="text/html" href="https://browse.library.kiwix.org/content/${fixture.name}" />
          <link rel="http://opds-spec.org/acquisition/open-access"
                type="application/x-zim"
                href="/zim/wikipedia/${fixture.fileName}"
                length="${fixture.length}" />
        </entry>
        """.trimIndent()

    private fun enqueueFeed(vararg entries: String) {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .setHeader("Content-Type", "application/atom+xml;profile=opds-catalog")
                .body(feed(*entries))
                .build(),
        )
    }

    private fun enqueueSidecar(content: String) {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .body(content)
                .build(),
        )
    }

    @Test
    fun `selects the configured entry and reads its version size date and checksum`() {
        enqueueFeed(
            catalogEntry(topNopic),
            catalogEntry(topMini),
            catalogEntry(allMini),
        )
        enqueueSidecar("$sha256  wikipedia_uk_top_mini_2026-10.zim")

        val result = runBlocking { adapter.check(entry()) }

        assertEquals("wikipedia_uk_top_mini_2026-10.zim", result.version.value)
        assertEquals(206087707L, result.version.sizeBytes)
        assertEquals(Instant.parse("2026-10-10T00:00:00Z"), result.version.publishedAt)
        assertEquals(sha256, result.version.sha256)
        assertEquals(server.url("/zim/wikipedia/wikipedia_uk_top_mini_2026-10.zim").toString(), result.url)
        assertEquals("wikipedia_uk_top_mini_2026-10.zim", result.fileName)

        val catalogRequest = server.takeRequest()
        assertEquals("GET", catalogRequest.method)
        assertEquals("/catalog/v2/entries", catalogRequest.url.encodedPath)
        assertEquals("lang=ukr&category=wikipedia&count=-1", catalogRequest.url.encodedQuery)
        assertEquals(USER_AGENT, catalogRequest.headers["User-Agent"])

        val checksumRequest = server.takeRequest()
        assertEquals("/zim/wikipedia/wikipedia_uk_top_mini_2026-10.zim.sha256", checksumRequest.url.encodedPath)
    }

    @Test
    fun `picks the newest snapshot when the catalogue lists several issues`() {
        enqueueFeed(
            catalogEntry(topMiniApril2025),
            catalogEntry(topMini),
            catalogEntry(topMiniJanuary),
        )

        val result = runBlocking { adapter.check(entry(checksumSidecar = false)) }

        assertEquals("wikipedia_uk_top_mini_2026-10.zim", result.version.value)
        assertEquals(206087707L, result.version.sizeBytes)
        assertNull(result.version.sha256)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `leaves checksum empty when the sidecar is missing`() {
        enqueueFeed(catalogEntry(topMini))
        server.enqueue(
            MockResponse
                .Builder()
                .code(404)
                .body("not found")
                .build(),
        )

        val result = runBlocking { adapter.check(entry()) }

        assertEquals("wikipedia_uk_top_mini_2026-10.zim", result.version.value)
        assertNull(result.version.sha256)
    }

    @Test
    fun `leaves checksum empty when the sidecar is malformed`() {
        enqueueFeed(catalogEntry(topMini))
        enqueueSidecar("not a checksum")

        val result = runBlocking { adapter.check(entry()) }

        assertNull(result.version.sha256)
    }

    @Test
    fun `normalizes uppercase checksums to lowercase`() {
        enqueueFeed(catalogEntry(topMini))
        enqueueSidecar("${sha256.uppercase()}  wikipedia_uk_top_mini_2026-10.zim")

        val result = runBlocking { adapter.check(entry()) }

        assertEquals(sha256, result.version.sha256)
    }

    @Test
    fun `accepts any flavour when the entry does not fix one`() {
        enqueueFeed(
            catalogEntry(topMini),
            catalogEntry(topMaxi),
        )

        val result = runBlocking { adapter.check(entry(flavour = null, checksumSidecar = false)) }

        assertEquals("wikipedia_uk_top_maxi_2026-10.zim", result.version.value)
        assertEquals(20L, result.version.sizeBytes)
    }

    @Test
    fun `fails when no catalogue entry matches the configured name and flavour`() {
        enqueueFeed(catalogEntry(allMini))

        val error =
            assertThrows(SourceCheckException::class.java) {
                runBlocking { adapter.check(entry()) }
            }

        assertEquals(SOURCE_ID, error.sourceId)
        assertTrue(error.message!!.contains("no entry"))
    }

    @Test
    fun `fails on an HTTP error from the catalogue`() {
        server.enqueue(MockResponse.Builder().code(503).build())

        val error =
            assertThrows(SourceCheckException::class.java) {
                runBlocking { adapter.check(entry()) }
            }

        assertTrue(error.message!!.contains("HTTP 503"))
    }

    @Test
    fun `fails on malformed catalogue XML`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .body("<feed><entry>")
                .build(),
        )

        val error =
            assertThrows(SourceCheckException::class.java) {
                runBlocking { adapter.check(entry()) }
            }

        assertTrue(error.message!!.contains("not valid XML"))
    }

    @Test
    fun `falls back to the updated stamp when dc issued is missing`() {
        val entryWithoutIssued =
            """
            <entry>
              <id>urn:uuid:no-issued</id>
              <title>Wikipedia</title>
              <updated>2026-07-16T00:00:00Z</updated>
              <name>wikipedia_uk_medicine</name>
              <flavour>mini</flavour>
              <link rel="http://opds-spec.org/acquisition/open-access"
                    type="application/x-zim"
                    href="/zim/wikipedia/wikipedia_uk_medicine_mini_2026-07.zim"
                    length="27038867" />
            </entry>
            """.trimIndent()
        enqueueFeed(entryWithoutIssued)

        val result =
            runBlocking {
                adapter.check(
                    entry(catalogName = "wikipedia_uk_medicine", flavour = "mini", checksumSidecar = false),
                )
            }

        assertEquals("wikipedia_uk_medicine_mini_2026-07.zim", result.version.value)
        assertEquals(Instant.parse("2026-07-16T00:00:00Z"), result.version.publishedAt)
        assertEquals(27038867L, result.version.sizeBytes)
    }

    private companion object {
        const val SOURCE_ID = "kiwix-wikipedia-uk-top-mini"
        const val USER_AGENT = "Stozhar/0.1.0 (Android)"

        val topMini =
            CatalogFixture(
                name = "wikipedia_uk_top",
                flavour = "mini",
                issued = "2026-10-10T00:00:00Z",
                fileName = "wikipedia_uk_top_mini_2026-10.zim",
                length = 206087707L,
            )
        val topNopic =
            CatalogFixture(
                name = "wikipedia_uk_top",
                flavour = "nopic",
                issued = "2026-10-10T00:00:00Z",
                fileName = "wikipedia_uk_top_nopic_2026-10.zim",
                length = 1005106095L,
            )
        val topMaxi =
            CatalogFixture(
                name = "wikipedia_uk_top",
                flavour = "maxi",
                issued = "2026-10-12T00:00:00Z",
                fileName = "wikipedia_uk_top_maxi_2026-10.zim",
                length = 20L,
            )
        val topMiniJanuary =
            CatalogFixture(
                name = "wikipedia_uk_top",
                flavour = "mini",
                issued = "2026-01-10T00:00:00Z",
                fileName = "wikipedia_uk_top_mini_2026-01.zim",
                length = 150L,
            )
        val topMiniApril2025 =
            CatalogFixture(
                name = "wikipedia_uk_top",
                flavour = "mini",
                issued = "2025-04-10T00:00:00Z",
                fileName = "wikipedia_uk_top_mini_2025-04.zim",
                length = 100L,
            )
        val allMini =
            CatalogFixture(
                name = "wikipedia_uk_all",
                flavour = "mini",
                issued = "2026-10-28T00:00:00Z",
                fileName = "wikipedia_uk_all_mini_2026-10.zim",
                length = 4769228127L,
            )
    }
}
