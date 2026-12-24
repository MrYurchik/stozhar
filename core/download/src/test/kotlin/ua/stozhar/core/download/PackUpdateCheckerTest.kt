package ua.stozhar.core.download

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.stozhar.core.model.PackState
import ua.stozhar.core.sources.SourceAdapters
import ua.stozhar.core.sources.SourceRegistry
import java.io.File
import java.time.Instant
import java.time.ZoneOffset

class PackUpdateCheckerTest {
    private lateinit var server: MockWebServer
    private lateinit var downloadStore: InMemoryDownloadStore
    private lateinit var updateStore: InMemoryUpdateCheckStore
    private val client = OkHttpClient()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        downloadStore = InMemoryDownloadStore()
        updateStore = InMemoryUpdateCheckStore()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun registryWithHttpPack(
        packId: String = "map-ukraine",
        sourceId: String = "mapsforge-map-ukraine",
        fileName: String = "ukraine.map",
    ): SourceRegistry {
        val url = server.url("/$fileName").toString()
        val json =
            """
            {
              "schemaVersion": 1,
              "verifiedAt": "2026-12-23",
              "sources": [
                {
                  "id": "$sourceId",
                  "packId": "$packId",
                  "packType": "MAP",
                  "type": "HTTP_FILE",
                  "updateSignal": "HTTP_ETAG",
                  "url": "$url",
                  "fileName": "$fileName",
                  "expectedSizeBytes": 1000,
                  "license": "ODbL 1.0",
                  "attribution": "OpenStreetMap contributors"
                }
              ]
            }
            """.trimIndent()
        return SourceRegistry.parse(json)
    }

    private fun checker(
        registry: SourceRegistry,
        network: NetworkStatus = NetworkStatus.WIFI,
        clock: () -> Long = { 1_798_066_500_000L },
    ): PackUpdateChecker =
        PackUpdateChecker(
            registry = registry,
            adapters = SourceAdapters.create(client, "Stozhar/0.1.0 (Android)") { "0.1.0" },
            downloadStore = downloadStore,
            updateStore = updateStore,
            networkMonitor = { network },
            clock = clock,
        )

    private suspend fun installPack(
        packId: String = "map-ukraine",
        version: String = "etag-v1",
        sizeBytes: Long = 873_985_569L,
    ) {
        downloadStore.upsert(
            DownloadRecord(
                packId = packId,
                sourceId = "mapsforge-map-ukraine",
                url = server.url("/ukraine.map").toString(),
                fileName = "ukraine.map",
                versionValue = version,
                expectedSizeBytes = sizeBytes,
                totalBytes = sizeBytes,
                downloadedBytes = sizeBytes,
                state = PackState.INSTALLED,
                updatedAt = 1L,
            ),
        )
    }

    @Test
    fun `etag change marks update available with date and size and ukrainian label`() =
        runBlocking {
            installPack(version = "etag-v1", sizeBytes = 873_985_569L)
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(200)
                    .setHeader("ETag", "\"etag-v2\"")
                    .setHeader("Content-Length", "900000000")
                    .setHeader("Last-Modified", "Wed, 23 Dec 2026 12:00:00 GMT")
                    .build(),
            )
            val subject = checker(registryWithHttpPack())

            val result = subject.checkPack("map-ukraine")!!

            assertEquals(PackUpdateStatus.UPDATE_AVAILABLE, result.status)
            assertTrue(result.updateAvailable)
            assertEquals("etag-v1", result.installedVersionValue)
            assertEquals("etag-v2", result.availableVersionValue)
            assertEquals(900_000_000L, result.availableSizeBytes)
            assertEquals(Instant.parse("2026-12-23T12:00:00Z"), result.availablePublishedAt)
            assertEquals("23.12.2026", UpdateCheckFormatter.formatDate(result.availablePublishedAt!!, ZoneOffset.UTC))
            assertEquals("858.3 MB", UpdateCheckFormatter.formatSizeBytes(result.availableSizeBytes!!))

            // Verify the Ukrainian string resource matches the acceptance criterion verbatim.
            val stringsXml = File("src/main/res/values/strings.xml").readText()
            assertTrue(stringsXml.contains("<string name=\"update_status_available\">Доступне оновлення</string>"))

            // Verify HEAD-only check: no payload was downloaded and installed row was not touched.
            val request = server.takeRequest()
            assertEquals("HEAD", request.method)
            assertEquals("\"etag-v1\"", request.headers["If-None-Match"])
            val installedRecord = downloadStore.find("map-ukraine")!!
            assertEquals(PackState.INSTALLED, installedRecord.state)
            assertEquals("etag-v1", installedRecord.versionValue)
        }

    @Test
    fun `http 304 reports up to date`() =
        runBlocking {
            installPack(version = "etag-v1", sizeBytes = 500_000L)
            server.enqueue(MockResponse.Builder().code(304).build())
            val subject = checker(registryWithHttpPack())

            val result = subject.checkPack("map-ukraine")!!

            assertEquals(PackUpdateStatus.UP_TO_DATE, result.status)
            assertFalse(result.updateAvailable)
            assertEquals("etag-v1", result.availableVersionValue)
            assertEquals(500_000L, result.availableSizeBytes)
            assertEquals("HEAD", server.takeRequest().method)
        }

    @Test
    fun `checkAll skips offline without overwriting stored update`() =
        runBlocking {
            installPack(version = "etag-v1")
            val previous =
                PackUpdateInfo(
                    packId = "map-ukraine",
                    sourceId = "mapsforge-map-ukraine",
                    status = PackUpdateStatus.UPDATE_AVAILABLE,
                    installedVersionValue = "etag-v1",
                    availableVersionValue = "etag-v2",
                    availableSizeBytes = 900_000_000L,
                    checkedAt = 100L,
                )
            updateStore.save(previous)
            val subject = checker(registryWithHttpPack(), network = NetworkStatus.NONE)

            val summary = subject.checkAll()

            assertTrue(summary.skippedOffline)
            assertEquals(0, summary.checkedCount)
            assertEquals(0, server.requestCount)
            assertEquals(previous, updateStore.find("map-ukraine"))
        }

    @Test
    fun `checkAll with wifiOnly skips cellular network`() =
        runBlocking {
            installPack(version = "etag-v1")
            val subject = checker(registryWithHttpPack(), network = NetworkStatus.CELLULAR)

            val summary = subject.checkAll(wifiOnly = true)

            assertTrue(summary.skippedOffline)
            assertEquals(0, summary.checkedCount)
            assertEquals(0, server.requestCount)
        }

    @Test
    fun `failure preserves previously discovered update metadata`() =
        runBlocking {
            installPack(version = "etag-v1")
            val previous =
                PackUpdateInfo(
                    packId = "map-ukraine",
                    sourceId = "mapsforge-map-ukraine",
                    status = PackUpdateStatus.UPDATE_AVAILABLE,
                    installedVersionValue = "etag-v1",
                    availableVersionValue = "etag-v2",
                    availablePublishedAt = Instant.parse("2026-12-20T00:00:00Z"),
                    availableSizeBytes = 900_000_000L,
                    resolvedUrl = server.url("/ukraine.map").toString(),
                    resolvedFileName = "ukraine.map",
                    checkedAt = 100L,
                )
            updateStore.save(previous)
            server.enqueue(MockResponse.Builder().code(500).build())
            val subject = checker(registryWithHttpPack())

            val result = subject.checkPack("map-ukraine")!!

            assertEquals(PackUpdateStatus.UPDATE_AVAILABLE, result.status)
            assertTrue(result.updateAvailable)
            assertEquals(PackUpdateChecker.CODE_SOURCE_CHECK_FAILED, result.errorCode)
            assertEquals("etag-v2", result.availableVersionValue)
            assertEquals(900_000_000L, result.availableSizeBytes)
            assertEquals(previous.availablePublishedAt, result.availablePublishedAt)
        }

    @Test
    fun `checkAll includes preserved update failures in summary failures`() =
        runBlocking {
            installPack(version = "etag-v1")
            val previous =
                PackUpdateInfo(
                    packId = "map-ukraine",
                    sourceId = "mapsforge-map-ukraine",
                    status = PackUpdateStatus.UPDATE_AVAILABLE,
                    installedVersionValue = "etag-v1",
                    availableVersionValue = "etag-v2",
                    checkedAt = 100L,
                )
            updateStore.save(previous)
            server.enqueue(MockResponse.Builder().code(503).build())
            val subject = checker(registryWithHttpPack())

            val summary = subject.checkAll()

            assertEquals(1, summary.checkedCount)
            assertEquals(1, summary.updatesAvailable.size)
            assertEquals(1, summary.failures.size)
            assertEquals(PackUpdateChecker.CODE_SOURCE_CHECK_FAILED, summary.failures.first().errorCode)
        }

    @Test
    fun `offline checkPack with no previous snapshot records installed version`() =
        runBlocking {
            installPack(version = "etag-v1")
            val subject = checker(registryWithHttpPack(), network = NetworkStatus.NONE)

            val result = subject.checkPack("map-ukraine")!!

            assertEquals(PackUpdateStatus.FAILED, result.status)
            assertEquals("etag-v1", result.installedVersionValue)
            assertEquals(NetworkBlockReason.NO_NETWORK.code, result.errorCode)
        }

    @Test
    fun `checkAll checks installed packs only by default and never auto-downloads`() =
        runBlocking {
            val url1 = server.url("/ukraine.map").toString()
            val url2 = server.url("/ukraine.poi").toString()
            val registry =
                SourceRegistry.parse(
                    """
                    {
                      "schemaVersion": 1,
                      "sources": [
                        {
                          "id": "map-src",
                          "packId": "map-ukraine",
                          "packType": "MAP",
                          "type": "HTTP_FILE",
                          "updateSignal": "HTTP_ETAG",
                          "url": "$url1",
                          "fileName": "ukraine.map",
                          "license": "ODbL",
                          "attribution": "OSM"
                        },
                        {
                          "id": "poi-src",
                          "packId": "poi-ukraine",
                          "packType": "POI",
                          "type": "HTTP_FILE",
                          "updateSignal": "HTTP_ETAG",
                          "url": "$url2",
                          "fileName": "ukraine.poi",
                          "license": "ODbL",
                          "attribution": "OSM"
                        }
                      ]
                    }
                    """.trimIndent(),
                )
            installPack(packId = "map-ukraine", version = "etag-v1")
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(200)
                    .setHeader("ETag", "\"etag-v2\"")
                    .setHeader("Content-Length", "123456789")
                    .build(),
            )
            val subject = checker(registry)

            val summary = subject.checkAll(includeUninstalled = false)

            assertEquals(1, summary.checkedCount)
            assertEquals(1, summary.updatesAvailable.size)
            assertEquals("map-ukraine", summary.updatesAvailable.first().packId)
            assertEquals(1, server.requestCount)
            assertEquals("HEAD", server.takeRequest().method)
            assertNull(updateStore.find("poi-ukraine"))
            assertNull(downloadStore.find("poi-ukraine"))
            assertNotNull(summary.updatesAvailable.first().toDownloadSpec())
        }

    @Test
    fun `checkPack returns null for unknown pack id`() =
        runBlocking {
            val subject = checker(registryWithHttpPack())
            assertNull(subject.checkPack("unknown-pack"))
            assertEquals(0, server.requestCount)
        }

    @Test
    fun `uninstalled pack check records metadata without marking update available`() =
        runBlocking {
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(200)
                    .setHeader("ETag", "\"etag-v1\"")
                    .setHeader("Content-Length", "4096")
                    .setHeader("Last-Modified", "Wed, 23 Dec 2026 08:00:00 GMT")
                    .build(),
            )
            val subject = checker(registryWithHttpPack())

            val result = subject.checkPack("map-ukraine")!!

            assertEquals(PackUpdateStatus.UP_TO_DATE, result.status)
            assertFalse(result.updateAvailable)
            assertEquals("etag-v1", result.availableVersionValue)
            assertEquals(4096L, result.availableSizeBytes)
        }
}

internal class InMemoryUpdateCheckStore : UpdateCheckStore {
    private val state = MutableStateFlow<Map<String, PackUpdateInfo>>(emptyMap())

    override suspend fun find(packId: String): PackUpdateInfo? = state.value[packId]

    override suspend fun listAll(): List<PackUpdateInfo> = state.value.values.toList()

    override suspend fun save(info: PackUpdateInfo) {
        state.value = state.value + (info.packId to info)
    }

    override suspend fun saveAll(items: List<PackUpdateInfo>) {
        if (items.isEmpty()) return
        val updated = state.value.toMutableMap()
        items.forEach { updated[it.packId] = it }
        state.value = updated
    }

    override suspend fun delete(packId: String) {
        state.value = state.value - packId
    }

    override fun observe(packId: String): Flow<PackUpdateInfo?> = state.map { it[packId] }

    override fun observeAll(): Flow<List<PackUpdateInfo>> = state.map { it.values.toList() }
}
