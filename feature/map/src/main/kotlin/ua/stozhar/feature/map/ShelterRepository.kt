package ua.stozhar.feature.map

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ua.stozhar.core.database.StozharDatabase
import ua.stozhar.core.database.dao.ShelterDao
import ua.stozhar.core.database.entity.ShelterSyncStateEntity
import ua.stozhar.core.database.entity.toEntity
import ua.stozhar.core.database.entity.toModel
import ua.stozhar.core.database.search.GeoBounds
import ua.stozhar.core.database.search.NearestPoiSearch
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.model.ShelterKind
import ua.stozhar.core.model.ShelterSource
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Outcome of loading or updating shelter records. */
sealed interface ShelterLoadOutcome {
    /** Deduplicated shelter records are available in Room. */
    data class Ready(
        val totalCount: Int,
        val mergedDuplicateCount: Int,
        val sources: List<ShelterSourceSummary>,
        val note: String? = null,
    ) : ShelterLoadOutcome

    /** No shelter records are installed locally yet. */
    data object Empty : ShelterLoadOutcome

    /** Loading or refreshing failed while keeping any prior local records intact. */
    data class Failed(
        val message: String,
    ) : ShelterLoadOutcome
}

/** HTTP conditional fetch result for one allowlisted shelter source. */
sealed interface ShelterFetchResult {
    data object NotModified : ShelterFetchResult

    data class Downloaded(
        val body: String,
        val etag: String?,
        val lastModified: String?,
    ) : ShelterFetchResult

    data class Error(
        val message: String,
    ) : ShelterFetchResult
}

/**
 * Offline-first repository for the CP-3 approved shelters map layer.
 *
 * Reads deduplicated records from the local Room `shelters` table so the map
 * works fully in airplane mode. Imports any locally cached snapshot files under
 * `<filesDir>/packs/shelters/`, and supports explicit allowlist-only updates
 * with conditional HTTP headers (`If-None-Match` / `If-Modified-Since`).
 */
class ShelterRepository(
    private val shelterDao: ShelterDao,
    private val locator: ShelterPackLocator,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val fetcher: suspend (ShelterSource, ShelterSyncStateEntity?) -> ShelterFetchResult = ::defaultHttpFetch,
) {
    private val syncMutex = Mutex()

    /** Loads stored shelters and imports any local snapshot files when available. */
    suspend fun loadOrImportLocal(): ShelterLoadOutcome =
        syncMutex.withLock {
            withContext(ioDispatcher) {
                val existingCount = shelterDao.count()
                if (existingCount > 0) {
                    return@withContext buildReadyOutcome(totalCount = existingCount, mergedDuplicateCount = 0)
                }
                val imported = importLocalSnapshots()
                if (imported.first == 0) {
                    ShelterLoadOutcome.Empty
                } else {
                    buildReadyOutcome(totalCount = imported.first, mergedDuplicateCount = imported.second)
                }
            }
        }

    /**
     * Refreshes all CP-3 allowlisted sources via conditional HTTP requests,
     * merges duplicates across municipal and Ministry datasets, and persists
     * the result to Room. Existing offline data is preserved on failure.
     */
    suspend fun refreshFromAllowlist(): ShelterLoadOutcome =
        syncMutex.withLock {
            withContext(ioDispatcher) {
                val allParsed = mutableListOf<Shelter>()
                var updatedSources = 0
                var failedSources = 0
                val now = System.currentTimeMillis()
                for (source in ShelterSourceRegistry.approvedSources) {
                    val step = refreshSingleSource(source, now)
                    allParsed += step.parsed
                    if (step.updated) updatedSources += 1
                    if (step.failed) failedSources += 1
                }
                if (allParsed.isEmpty()) {
                    val existing = shelterDao.count()
                    return@withContext if (existing > 0) {
                        buildReadyOutcome(totalCount = existing, mergedDuplicateCount = 0)
                    } else {
                        ShelterLoadOutcome.Failed("No approved shelter sources could be loaded")
                    }
                }
                val deduped = ShelterDeduplicator.deduplicate(allParsed)
                shelterDao.deleteAll()
                deduped.shelters.chunked(ShelterDefaults.IMPORT_CHUNK_SIZE).forEach { chunk ->
                    shelterDao.upsertAll(chunk.map { it.toEntity() })
                }
                val note = "updated=$updatedSources failed=$failedSources"
                buildReadyOutcome(deduped.shelters.size, deduped.mergedDuplicateCount, note)
            }
        }

    private data class SourceRefreshResult(
        val parsed: List<Shelter>,
        val updated: Boolean = false,
        val failed: Boolean = false,
    )

    private suspend fun refreshSingleSource(
        source: ShelterSource,
        now: Long,
    ): SourceRefreshResult {
        val previous = shelterDao.getSyncState(source.id)
        return when (val result = fetcher(source, previous)) {
            is ShelterFetchResult.Downloaded -> handleDownloadedSource(source, result, now)
            ShelterFetchResult.NotModified -> SourceRefreshResult(parsed = readLocalSnapshot(source))
            is ShelterFetchResult.Error -> SourceRefreshResult(parsed = readLocalSnapshot(source), failed = true)
        }
    }

    private suspend fun handleDownloadedSource(
        source: ShelterSource,
        result: ShelterFetchResult.Downloaded,
        now: Long,
    ): SourceRefreshResult {
        val datasetDate = result.lastModified ?: source.defaultDatasetDate
        val parsed = safeParse(source, result.body, datasetDate)
        if (parsed.isEmpty()) return SourceRefreshResult(emptyList())
        locator.sheltersDir().mkdirs()
        locator.fileFor(source).writeText(result.body)
        shelterDao.upsertSyncState(
            ShelterSyncStateEntity(
                sourceId = source.id,
                etag = result.etag,
                lastModified = result.lastModified,
                datasetDate = source.defaultDatasetDate,
                recordCount = parsed.size,
                updatedAtEpochMs = now,
                lastStatus = STATUS_OK,
            ),
        )
        return SourceRefreshResult(parsed = parsed, updated = true)
    }

    private fun readLocalSnapshot(source: ShelterSource): List<Shelter> =
        locator
            .findInstalledFile(source)
            ?.let { file ->
                safeParse(source, file.readText(), source.defaultDatasetDate)
            }.orEmpty()

    /** Queries shelters inside [bounds] matching [kinds], reporting truncation when capped. */
    suspend fun queryViewport(
        bounds: GeoBounds,
        kinds: Set<ShelterKind>,
        center: GeoPoint,
        limit: Int = ShelterDefaults.VIEWPORT_LIMIT,
    ): ShelterViewportResult =
        withContext(ioDispatcher) {
            if (kinds.isEmpty()) return@withContext ShelterViewportResult(emptyList(), truncated = false)
            val rows =
                shelterDao.findInBounds(
                    minLatitude = bounds.minLatitude,
                    maxLatitude = bounds.maxLatitude,
                    minLongitude = bounds.minLongitude,
                    maxLongitude = bounds.maxLongitude,
                    centerLatitude = center.latitude,
                    centerLongitude = center.longitude,
                    kinds = kinds.map { it.name },
                    limit = limit + 1,
                )
            val truncated = rows.size > limit
            val slice = if (truncated) rows.take(limit) else rows
            ShelterViewportResult(shelters = slice.map { it.toModel() }, truncated = truncated)
        }

    /** Returns up to [limit] nearest shelters within [radiusMeters] of [center]. */
    suspend fun nearest(
        center: GeoPoint,
        kinds: Set<ShelterKind>,
        radiusMeters: Double = ShelterDefaults.NEAREST_RADIUS_METERS,
        limit: Int = ShelterDefaults.PANEL_NEAREST_LIMIT,
    ): List<ShelterDistance> =
        withContext(ioDispatcher) {
            if (kinds.isEmpty()) return@withContext emptyList()
            val bounds = NearestPoiSearch.boundingBox(center, radiusMeters)
            val candidates =
                shelterDao.findInBounds(
                    minLatitude = bounds.minLatitude,
                    maxLatitude = bounds.maxLatitude,
                    minLongitude = bounds.minLongitude,
                    maxLongitude = bounds.maxLongitude,
                    centerLatitude = center.latitude,
                    centerLongitude = center.longitude,
                    kinds = kinds.map { it.name },
                    limit = ShelterDefaults.NEAREST_CANDIDATE_LIMIT,
                )
            candidates
                .map { entity ->
                    val model = entity.toModel()
                    ShelterDistance(model, NearestPoiSearch.haversineMeters(center, model.location))
                }.filter { it.distanceMeters <= radiusMeters }
                .sortedWith(compareBy<ShelterDistance> { it.distanceMeters }.thenBy { it.shelter.id })
                .take(limit)
        }

    private suspend fun importLocalSnapshots(): Pair<Int, Int> {
        val allParsed = mutableListOf<Shelter>()
        val now = System.currentTimeMillis()
        for (source in ShelterSourceRegistry.approvedSources) {
            val file = locator.findInstalledFile(source) ?: continue
            val parsed = safeParse(source, file.readText(), source.defaultDatasetDate)
            if (parsed.isNotEmpty()) {
                allParsed += parsed
                shelterDao.upsertSyncState(
                    ShelterSyncStateEntity(
                        sourceId = source.id,
                        datasetDate = source.defaultDatasetDate,
                        recordCount = parsed.size,
                        updatedAtEpochMs = now,
                        lastStatus = STATUS_LOCAL,
                    ),
                )
            }
        }
        if (allParsed.isEmpty()) return 0 to 0
        val deduped = ShelterDeduplicator.deduplicate(allParsed)
        shelterDao.deleteAll()
        deduped.shelters.chunked(ShelterDefaults.IMPORT_CHUNK_SIZE).forEach { chunk ->
            shelterDao.upsertAll(chunk.map { it.toEntity() })
        }
        return deduped.shelters.size to deduped.mergedDuplicateCount
    }

    private suspend fun buildReadyOutcome(
        totalCount: Int,
        mergedDuplicateCount: Int,
        note: String? = null,
    ): ShelterLoadOutcome.Ready {
        val states = shelterDao.getSyncStates().associateBy { it.sourceId }
        val summaries =
            ShelterSourceRegistry.approvedSources.mapNotNull { source ->
                val count = states[source.id]?.recordCount ?: shelterDao.countBySource(source.id)
                if (count <= 0) return@mapNotNull null
                ShelterSourceSummary(
                    sourceId = source.id,
                    name = source.name,
                    publisher = source.publisher,
                    datasetDate = states[source.id]?.datasetDate ?: source.defaultDatasetDate,
                    recordCount = count,
                    isStale = source.isStale,
                    isMonitoringSnapshot = source.isMonitoringSnapshot,
                )
            }
        return ShelterLoadOutcome.Ready(totalCount, mergedDuplicateCount, summaries, note)
    }

    private fun safeParse(
        source: ShelterSource,
        raw: String,
        datasetDate: String,
    ): List<Shelter> =
        try {
            ShelterParsers.parse(source, raw, datasetDate)
        } catch (_: IllegalArgumentException) {
            emptyList()
        } catch (_: kotlinx.serialization.SerializationException) {
            emptyList()
        }

    private companion object {
        const val STATUS_OK = "ok"
        const val STATUS_LOCAL = "local"
        const val HTTP_TIMEOUT_MS = 15_000
        const val HTTP_NOT_MODIFIED = 304
        const val HTTP_OK_START = 200
        const val HTTP_OK_END = 299

        fun defaultHttpFetch(
            source: ShelterSource,
            previous: ShelterSyncStateEntity?,
        ): ShelterFetchResult {
            if (!ShelterSourceRegistry.isApproved(source.id)) {
                return ShelterFetchResult.Error("Source not in CP-3 allowlist: ${source.id}")
            }
            var connection: HttpURLConnection? = null
            return try {
                connection =
                    (URL(source.downloadUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = HTTP_TIMEOUT_MS
                        readTimeout = HTTP_TIMEOUT_MS
                        requestMethod = "GET"
                        if (source.requiresBrowserUserAgent) {
                            setRequestProperty("User-Agent", ShelterDefaults.BROWSER_USER_AGENT)
                        }
                        previous?.etag?.let { setRequestProperty("If-None-Match", it) }
                        previous?.lastModified?.let { setRequestProperty("If-Modified-Since", it) }
                    }
                val code = connection.responseCode
                when (code) {
                    HTTP_NOT_MODIFIED -> {
                        ShelterFetchResult.NotModified
                    }

                    in HTTP_OK_START..HTTP_OK_END -> {
                        val body = connection.inputStream.bufferedReader().use { it.readText() }
                        ShelterFetchResult.Downloaded(
                            body = body,
                            etag = connection.getHeaderField("ETag"),
                            lastModified = connection.getHeaderField("Last-Modified"),
                        )
                    }

                    else -> {
                        ShelterFetchResult.Error("HTTP $code")
                    }
                }
            } catch (error: IOException) {
                ShelterFetchResult.Error(error.message ?: error.javaClass.simpleName)
            } finally {
                connection?.disconnect()
            }
        }
    }
}

/** Process-wide holder reusing a single Room database instance for shelters. */
object ShelterRepositoryProvider {
    @Volatile
    private var instance: ShelterRepository? = null

    fun get(context: Context): ShelterRepository =
        instance
            ?: synchronized(this) {
                instance
                    ?: ShelterRepository(
                        shelterDao = StozharDatabase.create(context.applicationContext).shelterDao(),
                        locator = ShelterPackLocator.from(context.applicationContext),
                    ).also { created -> instance = created }
            }
}
