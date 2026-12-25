package ua.stozhar.feature.map

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.stozhar.core.database.dao.ShelterDao
import ua.stozhar.core.database.entity.ShelterEntity
import ua.stozhar.core.database.entity.ShelterSyncStateEntity
import java.io.ByteArrayInputStream
import java.io.IOException

class ShelterRepositoryTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun newLocator(): ShelterPackLocator = ShelterPackLocator(tempFolder.root)

    @Test
    fun refreshReplacesStaleRecordsTransactionallyAndMergesDuplicates() =
        runBlocking {
            val dao = FakeShelterDao()
            val fetchedIds = mutableListOf<String>()
            var kyivVersion = 1
            val repo =
                ShelterRepository(
                    shelterDao = dao,
                    locator = newLocator(),
                    ioDispatcher = Dispatchers.Unconfined,
                    fetcher = { source, _ ->
                        fetchedIds += source.id
                        when (source.id) {
                            ShelterSourceRegistry.ID_KYIV_SHELTERS -> {
                                val body =
                                    if (kyivVersion == 1) {
                                        kyivFeatureJson("k1", "Old", 50.4501, 30.5234, "вул. Хрещатик, 1") +
                                            kyivFeatureJson("k2", "Stale", 50.4601, 30.5334, "вул. Садова, 2")
                                    } else {
                                        kyivFeatureJson("k1", "Updated", 50.4501, 30.5234, "вул. Хрещатик, 1")
                                    }
                                ShelterFetchResult.Downloaded(
                                    body = wrapFeatures(body),
                                    etag = "\"v$kyivVersion\"",
                                    lastModified = "Wed, 24 Dec 2025 13:12:58 GMT",
                                    contentType = "application/json",
                                )
                            }

                            ShelterSourceRegistry.ID_ZAKARPATTIA_SHELTERS -> {
                                ShelterFetchResult.Downloaded(
                                    body = zakarpattiaDupOfKyiv(),
                                    etag = "\"z1\"",
                                    lastModified = "Thu, 20 Jun 2024 13:23:57 GMT",
                                    contentType = "application/json",
                                )
                            }

                            else -> {
                                ShelterFetchResult.Error("offline")
                            }
                        }
                    },
                )

            val first = repo.refreshFromAllowlist()
            assertTrue(first is ShelterLoadOutcome.Ready)
            // mininfra-barrier-free is disabled by default so it must not be fetched.
            assertFalse(ShelterSourceRegistry.ID_MININFRA_BARRIER_FREE in fetchedIds)
            assertEquals(1, dao.replaceAllCalls)
            assertEquals(2, dao.rows.size)
            assertEquals(1, (first as ShelterLoadOutcome.Ready).mergedDuplicateCount)
            assertEquals("2025-12-24", dao.syncStates[ShelterSourceRegistry.ID_KYIV_SHELTERS]?.datasetDate)

            kyivVersion = 2
            val second = repo.refreshFromAllowlist()
            assertTrue(second is ShelterLoadOutcome.Ready)
            assertEquals(2, dao.replaceAllCalls)
            assertEquals(1, dao.rows.size)
            assertEquals("Updated", dao.rows.single().name)
        }

    @Test
    fun emptyAndHtmlResponsesPreserveCachedSnapshotAndRecordError() =
        runBlocking {
            val dao = FakeShelterDao()
            var mode = "valid"
            val repo =
                ShelterRepository(
                    shelterDao = dao,
                    locator = newLocator(),
                    ioDispatcher = Dispatchers.Unconfined,
                    fetcher = { source, _ ->
                        if (source.id != ShelterSourceRegistry.ID_KYIV_SHELTERS) {
                            ShelterFetchResult.Error("skip")
                        } else {
                            when (mode) {
                                "valid" -> {
                                    val body = kyivFeatureJson("k1", "Cached", 50.4501, 30.5234, "вул. Хрещатик, 1")
                                    ShelterFetchResult.Downloaded(
                                        body = wrapFeatures(body),
                                        etag = "\"v1\"",
                                        lastModified = "Wed, 24 Dec 2025 13:12:58 GMT",
                                        contentType = "application/json",
                                    )
                                }

                                "html" -> {
                                    ShelterFetchResult.Downloaded(
                                        body = "<!DOCTYPE html><html><body>challenge</body></html>",
                                        etag = null,
                                        lastModified = null,
                                        contentType = "text/html; charset=UTF-8",
                                    )
                                }

                                else -> {
                                    ShelterFetchResult.Downloaded(
                                        body = """{"features":[]}""",
                                        etag = null,
                                        lastModified = null,
                                        contentType = "application/json",
                                    )
                                }
                            }
                        }
                    },
                )

            repo.refreshFromAllowlist()
            assertEquals(1, dao.rows.size)

            mode = "html"
            repo.refreshFromAllowlist()
            assertEquals(1, dao.rows.size)
            val htmlStatus = dao.syncStates[ShelterSourceRegistry.ID_KYIV_SHELTERS]?.lastStatus.orEmpty()
            assertTrue(htmlStatus.startsWith(ShelterRepository.STATUS_ERROR_PREFIX))
            assertEquals("2025-12-24", dao.syncStates[ShelterSourceRegistry.ID_KYIV_SHELTERS]?.datasetDate)

            mode = "empty"
            repo.refreshFromAllowlist()
            assertEquals(1, dao.rows.size)
            val emptyStatus = dao.syncStates[ShelterSourceRegistry.ID_KYIV_SHELTERS]?.lastStatus.orEmpty()
            assertTrue(emptyStatus.startsWith(ShelterRepository.STATUS_ERROR_PREFIX))
            assertEquals("2025-12-24", dao.syncStates[ShelterSourceRegistry.ID_KYIV_SHELTERS]?.datasetDate)
        }

    @Test
    fun notModifiedRetainsNormalizedDatasetDateFromPriorSync() =
        runBlocking {
            val dao = FakeShelterDao()
            var returnNotModified = false
            val repo =
                ShelterRepository(
                    shelterDao = dao,
                    locator = newLocator(),
                    ioDispatcher = Dispatchers.Unconfined,
                    fetcher = { source, previous ->
                        if (source.id != ShelterSourceRegistry.ID_KYIV_SHELTERS) {
                            ShelterFetchResult.Error("skip")
                        } else if (returnNotModified) {
                            assertEquals("\"v1\"", previous?.etag)
                            ShelterFetchResult.NotModified
                        } else {
                            val body = kyivFeatureJson("k1", "Cached", 50.4501, 30.5234, "вул. Хрещатик, 1")
                            ShelterFetchResult.Downloaded(
                                body = wrapFeatures(body),
                                etag = "\"v1\"",
                                lastModified = "Wed, 24 Dec 2025 13:12:58 GMT",
                                contentType = "application/json",
                            )
                        }
                    },
                )

            repo.refreshFromAllowlist()
            returnNotModified = true
            val outcome = repo.refreshFromAllowlist() as ShelterLoadOutcome.Ready
            assertEquals(1, dao.rows.size)
            assertEquals("2025-12-24", dao.rows.single().datasetDate)
            val kyivSummary = outcome.sources.first { it.sourceId == ShelterSourceRegistry.ID_KYIV_SHELTERS }
            assertEquals("2025-12-24", kyivSummary.datasetDate)
            assertFalse(kyivSummary.isError)
            val failedSources = outcome.sources.filter { it.sourceId != ShelterSourceRegistry.ID_KYIV_SHELTERS }
            assertTrue(failedSources.all { it.isError })
        }

    @Test
    fun notModifiedClearsStaleErrorStatusAfterRecovery() =
        runBlocking {
            val dao = FakeShelterDao()
            var mode = "download"
            val repo =
                ShelterRepository(
                    shelterDao = dao,
                    locator = newLocator(),
                    ioDispatcher = Dispatchers.Unconfined,
                    fetcher = { source, previous ->
                        if (source.id != ShelterSourceRegistry.ID_KYIV_SHELTERS) {
                            ShelterFetchResult.Error("skip")
                        } else {
                            when (mode) {
                                "download" -> {
                                    val body = kyivFeatureJson("k1", "Cached", 50.4501, 30.5234, "вул. Хрещатик, 1")
                                    ShelterFetchResult.Downloaded(
                                        body = wrapFeatures(body),
                                        etag = "\"v1\"",
                                        lastModified = "Wed, 24 Dec 2025 13:12:58 GMT",
                                        contentType = "application/json",
                                    )
                                }

                                "error" -> {
                                    ShelterFetchResult.Error("HTTP 403")
                                }

                                else -> {
                                    assertEquals("\"v1\"", previous?.etag)
                                    ShelterFetchResult.NotModified
                                }
                            }
                        }
                    },
                )

            repo.refreshFromAllowlist()

            mode = "error"
            val failedOutcome = repo.refreshFromAllowlist() as ShelterLoadOutcome.Ready
            val failedKyiv = failedOutcome.sources.first { it.sourceId == ShelterSourceRegistry.ID_KYIV_SHELTERS }
            assertTrue(failedKyiv.isError)
            assertEquals("HTTP 403", failedKyiv.errorReason)
            assertEquals("error:HTTP 403", dao.syncStates[ShelterSourceRegistry.ID_KYIV_SHELTERS]?.lastStatus)

            mode = "not-modified"
            val recoveredOutcome = repo.refreshFromAllowlist() as ShelterLoadOutcome.Ready
            val recoveredKyiv = recoveredOutcome.sources.first { it.sourceId == ShelterSourceRegistry.ID_KYIV_SHELTERS }
            assertFalse(recoveredKyiv.isError)
            assertNull(recoveredKyiv.errorReason)
            assertEquals("2025-12-24", recoveredKyiv.datasetDate)
            assertEquals(
                ShelterRepository.STATUS_OK,
                dao.syncStates[ShelterSourceRegistry.ID_KYIV_SHELTERS]?.lastStatus,
            )
            assertEquals("\"v1\"", dao.syncStates[ShelterSourceRegistry.ID_KYIV_SHELTERS]?.etag)
            assertEquals(1, dao.rows.size)
        }

    @Test
    fun normalizeDatasetDateHandlesRfc7231AndIsoAndFallback() {
        assertEquals(
            "2025-12-24",
            ShelterRepository.normalizeDatasetDate("Wed, 24 Dec 2025 13:12:58 GMT", "2020-01-01"),
        )
        assertEquals(
            "2026-08-26",
            ShelterRepository.normalizeDatasetDate("2026-08-26T07:43:54.469195", "2020-01-01"),
        )
        assertEquals(
            "2020-01-01",
            ShelterRepository.normalizeDatasetDate("not-a-date", "2020-01-01"),
        )
    }

    @Test(expected = IOException::class)
    fun readBoundedUtf8RejectsPayloadExceedingMaxBytes() {
        val stream = ByteArrayInputStream("abcdefghijk".toByteArray(Charsets.UTF_8))
        ShelterRepository.readBoundedUtf8(stream, maxBytes = 5L)
    }

    @Test
    fun partialFailuresAreSurfacedInReadySourcesEvenWithZeroRecords() =
        runBlocking {
            val dao = FakeShelterDao()
            val repo =
                ShelterRepository(
                    shelterDao = dao,
                    locator = newLocator(),
                    ioDispatcher = Dispatchers.Unconfined,
                    fetcher = { source, _ ->
                        when (source.id) {
                            ShelterSourceRegistry.ID_KYIV_SHELTERS -> {
                                val feature = kyivFeatureJson("k1", "OK", 50.4501, 30.5234, "вул. Хрещатик, 1")
                                ShelterFetchResult.Downloaded(
                                    body = wrapFeatures(feature),
                                    etag = null,
                                    lastModified = "Wed, 24 Dec 2025 13:12:58 GMT",
                                    contentType = "application/json",
                                )
                            }

                            ShelterSourceRegistry.ID_LVIV_PROTECTIVE -> {
                                ShelterFetchResult.Error("HTTP 403")
                            }

                            else -> {
                                ShelterFetchResult.NotModified
                            }
                        }
                    },
                )

            val outcome = repo.refreshFromAllowlist() as ShelterLoadOutcome.Ready
            val kyiv = outcome.sources.first { it.sourceId == ShelterSourceRegistry.ID_KYIV_SHELTERS }
            val lviv = outcome.sources.first { it.sourceId == ShelterSourceRegistry.ID_LVIV_PROTECTIVE }
            assertFalse(kyiv.isError)
            assertNull(kyiv.errorReason)
            assertTrue(lviv.isError)
            assertEquals("HTTP 403", lviv.errorReason)
            assertEquals(0, lviv.recordCount)
        }

    @Test
    fun buildRequestSendsBrowserHeadersForBrowserUaSources() {
        val lviv = requireNotNull(ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_LVIV_PROTECTIVE))
        val previous =
            ShelterSyncStateEntity(
                sourceId = lviv.id,
                etag = "\"etag-1\"",
                lastModified = "Wed, 02 Dec 2026 14:37:10 GMT",
                datasetDate = "2026-12-02",
                recordCount = 10,
                updatedAtEpochMs = 0L,
                lastStatus = ShelterRepository.STATUS_OK,
            )
        val request = ShelterRepository.buildRequest(lviv, previous)
        assertEquals(ShelterDefaults.BROWSER_USER_AGENT, request.header("User-Agent"))
        assertEquals(ShelterDefaults.BROWSER_ACCEPT, request.header("Accept"))
        assertEquals(ShelterDefaults.BROWSER_ACCEPT_LANGUAGE, request.header("Accept-Language"))
        assertEquals(ShelterDefaults.BROWSER_SEC_FETCH_DEST, request.header("Sec-Fetch-Dest"))
        assertEquals(ShelterDefaults.BROWSER_SEC_FETCH_MODE, request.header("Sec-Fetch-Mode"))
        assertEquals(ShelterDefaults.BROWSER_SEC_FETCH_SITE, request.header("Sec-Fetch-Site"))
        assertEquals("\"etag-1\"", request.header("If-None-Match"))
        assertEquals("Wed, 02 Dec 2026 14:37:10 GMT", request.header("If-Modified-Since"))

        val chernivtsi =
            requireNotNull(
                ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_CHERNIVTSI_INVINCIBILITY),
            )
        val appRequest = ShelterRepository.buildRequest(chernivtsi, previous = null)
        assertEquals(ShelterDefaults.APP_USER_AGENT, appRequest.header("User-Agent"))
        assertNull(appRequest.header("Sec-Fetch-Mode"))
    }

    @Test
    fun httpFetchWithClientHandlesOkNotModifiedAndForbidden() {
        val server = MockWebServer()
        server.start()
        try {
            val client = OkHttpClient()
            val lviv = requireNotNull(ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_LVIV_PROTECTIVE))
            val url = server.url("/shelters.csv").toString()

            server.enqueue(
                MockResponse
                    .Builder()
                    .code(200)
                    .addHeader("Content-Type", "text/csv")
                    .addHeader("ETag", "\"v2\"")
                    .body("col\nval\n")
                    .build(),
            )
            val okResult = ShelterRepository.httpFetchWithClient(client, lviv, previous = null, urlOverride = url)
            assertTrue(okResult is ShelterFetchResult.Downloaded)
            val downloaded = okResult as ShelterFetchResult.Downloaded
            assertEquals("text/csv", downloaded.contentType)
            assertEquals("\"v2\"", downloaded.etag)
            val recorded = server.takeRequest()
            assertEquals(ShelterDefaults.BROWSER_USER_AGENT, recorded.headers["User-Agent"])
            assertEquals(ShelterDefaults.BROWSER_SEC_FETCH_MODE, recorded.headers["Sec-Fetch-Mode"])

            server.enqueue(MockResponse.Builder().code(304).build())
            val notModified = ShelterRepository.httpFetchWithClient(client, lviv, previous = null, urlOverride = url)
            assertTrue(notModified is ShelterFetchResult.NotModified)

            server.enqueue(
                MockResponse
                    .Builder()
                    .code(403)
                    .addHeader("Content-Type", "text/html; charset=UTF-8")
                    .addHeader("cf-mitigated", "challenge")
                    .body("<html>challenge</html>")
                    .build(),
            )
            val forbidden = ShelterRepository.httpFetchWithClient(client, lviv, previous = null, urlOverride = url)
            assertEquals(ShelterFetchResult.Error("HTTP 403"), forbidden)
        } finally {
            server.close()
        }
    }

    private fun wrapFeatures(featuresBody: String): String = "{\"features\":[${featuresBody.trimEnd(',')}]}"

    private fun kyivFeatureJson(
        id: String,
        name: String,
        lat: Double,
        lon: Double,
        address: String,
    ): String =
        """
        {
          "geometry": {"type": "Point", "coordinates": [$lon, $lat]},
          "properties": {"objectid": "$id", "name_po": "$name", "address": "$address", "type": "найпростіше укриття"}
        },
        """.trimIndent()

    private fun zakarpattiaDupOfKyiv(): String =
        """
        {
          "type": "FeatureCollection",
          "features": [
            {
              "geometry": {"type": "Point", "coordinates": [30.52345, 50.45015]},
              "properties": {"Number": "z1", "City": "", "Adress": "вул. Хрещатик, 1", "Name": "Dup"}
            }
          ]
        }
        """.trimIndent()

    private class FakeShelterDao : ShelterDao {
        val rows = mutableListOf<ShelterEntity>()
        val syncStates = mutableMapOf<String, ShelterSyncStateEntity>()
        var replaceAllCalls = 0

        override suspend fun upsertAll(shelters: List<ShelterEntity>) {
            val byId = rows.associateBy { it.id }.toMutableMap()
            shelters.forEach { byId[it.id] = it }
            rows.clear()
            rows.addAll(byId.values)
        }

        override suspend fun getAll(): List<ShelterEntity> = rows.toList()

        override suspend fun count(): Int = rows.size

        override suspend fun countBySource(sourceId: String): Int = rows.count { it.sourceId == sourceId }

        override suspend fun deleteAll() {
            rows.clear()
        }

        override suspend fun deleteBySource(sourceId: String) {
            rows.removeAll { it.sourceId == sourceId }
        }

        override suspend fun replaceAll(
            shelters: List<ShelterEntity>,
            chunkSize: Int,
        ) {
            replaceAllCalls += 1
            super.replaceAll(shelters, chunkSize)
        }

        override suspend fun findInBounds(
            minLatitude: Double,
            maxLatitude: Double,
            minLongitude: Double,
            maxLongitude: Double,
            centerLatitude: Double,
            centerLongitude: Double,
            kinds: List<String>,
            limit: Int,
        ): List<ShelterEntity> = emptyList()

        override suspend fun upsertSyncState(state: ShelterSyncStateEntity) {
            syncStates[state.sourceId] = state
        }

        override suspend fun getSyncState(sourceId: String): ShelterSyncStateEntity? = syncStates[sourceId]

        override suspend fun getSyncStates(): List<ShelterSyncStateEntity> = syncStates.values.toList()
    }
}
