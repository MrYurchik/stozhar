package ua.stozhar.feature.map

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
            assertEquals("2025-12-24", outcome.sources.single().datasetDate)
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
