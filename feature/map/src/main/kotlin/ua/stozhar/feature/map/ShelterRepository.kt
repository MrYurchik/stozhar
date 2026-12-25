package ua.stozhar.feature.map

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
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
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit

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
        val contentType: String? = null,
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
@Suppress("TooManyFunctions")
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
     * Refreshes CP-3 allowlisted sources via conditional HTTP requests, merges
     * duplicates across municipal and Ministry datasets, and atomically replaces
     * stored rows inside a Room transaction. Existing offline snapshots are
     * preserved on failure, empty parses, or HTML responses.
     *
     * Sources with [ShelterSource.isEnabledByDefault] set to `false` (such as the
     * ~27.2 MB Ministry monitoring GeoJSON) are skipped unless [includeOptIn] is `true`.
     */
    suspend fun refreshFromAllowlist(includeOptIn: Boolean = false): ShelterLoadOutcome =
        syncMutex.withLock {
            withContext(ioDispatcher) {
                val allParsed = mutableListOf<Shelter>()
                var updatedSources = 0
                var failedSources = 0
                var skippedSources = 0
                val now = System.currentTimeMillis()
                for (source in ShelterSourceRegistry.approvedSources) {
                    val previous = shelterDao.getSyncState(source.id)
                    if (!source.isEnabledByDefault && !includeOptIn) {
                        skippedSources += 1
                        allParsed += readLocalSnapshot(source, previous)
                        continue
                    }
                    val step = refreshSingleSource(source, previous, now)
                    allParsed += step.parsed
                    if (step.updated) updatedSources += 1
                    if (step.failed) failedSources += 1
                }
                if (allParsed.isEmpty()) {
                    val existing = shelterDao.count()
                    val note = "updated=$updatedSources failed=$failedSources skipped=$skippedSources"
                    return@withContext if (existing > 0) {
                        buildReadyOutcome(totalCount = existing, mergedDuplicateCount = 0, note = note)
                    } else {
                        ShelterLoadOutcome.Failed("No approved shelter sources could be loaded")
                    }
                }
                val deduped = ShelterDeduplicator.deduplicate(allParsed)
                shelterDao.replaceAll(
                    shelters = deduped.shelters.map { it.toEntity() },
                    chunkSize = ShelterDefaults.IMPORT_CHUNK_SIZE,
                )
                val note = "updated=$updatedSources failed=$failedSources skipped=$skippedSources"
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
        previous: ShelterSyncStateEntity?,
        now: Long,
    ): SourceRefreshResult =
        when (val result = fetcher(source, previous)) {
            is ShelterFetchResult.Downloaded -> {
                handleDownloadedSource(source, result, previous, now)
            }

            ShelterFetchResult.NotModified -> {
                if (previous != null && previous.lastStatus.startsWith(STATUS_ERROR_PREFIX)) {
                    shelterDao.upsertSyncState(
                        previous.copy(
                            updatedAtEpochMs = now,
                            lastStatus = STATUS_OK,
                        ),
                    )
                }
                SourceRefreshResult(parsed = readLocalSnapshot(source, previous))
            }

            is ShelterFetchResult.Error -> {
                recordSyncError(source, previous, now, result.message)
                SourceRefreshResult(parsed = readLocalSnapshot(source, previous), failed = true)
            }
        }

    private suspend fun handleDownloadedSource(
        source: ShelterSource,
        result: ShelterFetchResult.Downloaded,
        previous: ShelterSyncStateEntity?,
        now: Long,
    ): SourceRefreshResult {
        val isHtml = ShelterParsers.isHtmlContentType(result.contentType) || ShelterParsers.looksLikeHtml(result.body)
        val datasetDate = normalizeDatasetDate(result.lastModified, source.defaultDatasetDate)
        val parsed = if (isHtml) emptyList() else safeParse(source, result.body, datasetDate)
        if (isHtml || parsed.isEmpty()) {
            val reason = if (isHtml) "html-response" else "empty-or-invalid-payload"
            recordSyncError(source, previous, now, reason)
            return SourceRefreshResult(parsed = readLocalSnapshot(source, previous), failed = true)
        }
        locator.sheltersDir().mkdirs()
        locator.fileFor(source).writeText(result.body)
        shelterDao.upsertSyncState(
            ShelterSyncStateEntity(
                sourceId = source.id,
                etag = result.etag,
                lastModified = result.lastModified,
                datasetDate = datasetDate,
                recordCount = parsed.size,
                updatedAtEpochMs = now,
                lastStatus = STATUS_OK,
            ),
        )
        return SourceRefreshResult(parsed = parsed, updated = true)
    }

    private suspend fun recordSyncError(
        source: ShelterSource,
        previous: ShelterSyncStateEntity?,
        now: Long,
        reason: String,
    ) {
        shelterDao.upsertSyncState(
            ShelterSyncStateEntity(
                sourceId = source.id,
                etag = previous?.etag,
                lastModified = previous?.lastModified,
                datasetDate = previous?.datasetDate ?: source.defaultDatasetDate,
                recordCount = previous?.recordCount ?: 0,
                updatedAtEpochMs = now,
                lastStatus = "$STATUS_ERROR_PREFIX$reason",
            ),
        )
    }

    private fun readLocalSnapshot(
        source: ShelterSource,
        previous: ShelterSyncStateEntity?,
    ): List<Shelter> =
        locator
            .findInstalledFile(source)
            ?.takeIf { it.length() <= ShelterDefaults.MAX_DOWNLOAD_BYTES }
            ?.let { file ->
                val datasetDate = previous?.datasetDate ?: source.defaultDatasetDate
                val raw = file.readText()
                if (ShelterParsers.looksLikeHtml(raw)) emptyList() else safeParse(source, raw, datasetDate)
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
            val parsed = importOneLocalSnapshot(source, now)
            allParsed += parsed
        }
        if (allParsed.isEmpty()) return 0 to 0
        val deduped = ShelterDeduplicator.deduplicate(allParsed)
        shelterDao.replaceAll(
            shelters = deduped.shelters.map { it.toEntity() },
            chunkSize = ShelterDefaults.IMPORT_CHUNK_SIZE,
        )
        return deduped.shelters.size to deduped.mergedDuplicateCount
    }

    private suspend fun importOneLocalSnapshot(
        source: ShelterSource,
        now: Long,
    ): List<Shelter> {
        val file =
            locator
                .findInstalledFile(source)
                ?.takeIf { it.length() <= ShelterDefaults.MAX_DOWNLOAD_BYTES }
                ?: return emptyList()
        val previous = shelterDao.getSyncState(source.id)
        val datasetDate = previous?.datasetDate ?: source.defaultDatasetDate
        val raw = file.readText()
        val parsed = if (ShelterParsers.looksLikeHtml(raw)) emptyList() else safeParse(source, raw, datasetDate)
        if (parsed.isNotEmpty()) {
            shelterDao.upsertSyncState(
                ShelterSyncStateEntity(
                    sourceId = source.id,
                    etag = previous?.etag,
                    lastModified = previous?.lastModified,
                    datasetDate = datasetDate,
                    recordCount = parsed.size,
                    updatedAtEpochMs = now,
                    lastStatus = STATUS_LOCAL,
                ),
            )
        }
        return parsed
    }

    private suspend fun buildReadyOutcome(
        totalCount: Int,
        mergedDuplicateCount: Int,
        note: String? = null,
    ): ShelterLoadOutcome.Ready {
        val states = shelterDao.getSyncStates().associateBy { it.sourceId }
        val summaries =
            ShelterSourceRegistry.approvedSources.mapNotNull { source ->
                val state = states[source.id]
                val count = state?.recordCount ?: shelterDao.countBySource(source.id)
                val lastStatus = state?.lastStatus
                val hasError = lastStatus?.startsWith(STATUS_ERROR_PREFIX) == true
                if (count <= 0 && !hasError) return@mapNotNull null
                ShelterSourceSummary(
                    sourceId = source.id,
                    name = source.name,
                    publisher = source.publisher,
                    datasetDate = state?.datasetDate ?: source.defaultDatasetDate,
                    recordCount = count,
                    isStale = source.isStale,
                    isMonitoringSnapshot = source.isMonitoringSnapshot,
                    lastStatus = lastStatus,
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

    companion object {
        const val STATUS_OK = "ok"
        const val STATUS_LOCAL = "local"
        const val STATUS_ERROR_PREFIX = "error:"
        private const val HTTP_TIMEOUT_MS = 15_000L
        private const val HTTP_NOT_MODIFIED = 304
        private const val HTTP_OK_START = 200
        private const val HTTP_OK_END = 299
        private const val ISO_DATE_LENGTH = 10
        private const val READ_BUFFER_BYTES = 8 * 1024
        private val ISO_DATE_PREFIX = Regex("^\\d{4}-\\d{2}-\\d{2}")
        private val defaultHttpClient: OkHttpClient by lazy {
            OkHttpClient
                .Builder()
                .connectTimeout(HTTP_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .readTimeout(HTTP_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .followRedirects(true)
                .build()
        }

        /**
         * Normalizes an HTTP `Last-Modified` (RFC 7231 / RFC 1123) or ISO-8601
         * timestamp to `YYYY-MM-DD`, falling back to [fallback] when blank or unparseable.
         */
        internal fun normalizeDatasetDate(
            raw: String?,
            fallback: String,
        ): String {
            val trimmed = raw?.trim().orEmpty()
            return when {
                trimmed.isEmpty() -> {
                    fallback
                }

                ISO_DATE_PREFIX.containsMatchIn(trimmed) -> {
                    trimmed.take(ISO_DATE_LENGTH)
                }

                else -> {
                    try {
                        ZonedDateTime
                            .parse(trimmed, DateTimeFormatter.RFC_1123_DATE_TIME)
                            .toLocalDate()
                            .format(DateTimeFormatter.ISO_LOCAL_DATE)
                    } catch (_: DateTimeParseException) {
                        fallback
                    }
                }
            }
        }

        /**
         * Reads up to [maxBytes] UTF-8 bytes from [stream], throwing [IOException]
         * immediately if the response exceeds the cap.
         */
        internal fun readBoundedUtf8(
            stream: InputStream,
            maxBytes: Long,
        ): String {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(READ_BUFFER_BYTES)
            var total = 0L
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) {
                    throw IOException("Payload exceeds limit of $maxBytes bytes")
                }
                output.write(buffer, 0, read)
            }
            return output.toString(Charsets.UTF_8.name())
        }

        private fun defaultHttpFetch(
            source: ShelterSource,
            previous: ShelterSyncStateEntity?,
        ): ShelterFetchResult = httpFetchWithClient(defaultHttpClient, source, previous)

        internal fun httpFetchWithClient(
            client: OkHttpClient,
            source: ShelterSource,
            previous: ShelterSyncStateEntity?,
            urlOverride: String? = null,
        ): ShelterFetchResult {
            if (!ShelterSourceRegistry.isApproved(source.id)) {
                return ShelterFetchResult.Error("Source not in CP-3 allowlist: ${source.id}")
            }
            return try {
                val request = buildRequest(source, previous, urlOverride)
                client.newCall(request).execute().use { response ->
                    when (val code = response.code) {
                        HTTP_NOT_MODIFIED -> ShelterFetchResult.NotModified
                        in HTTP_OK_START..HTTP_OK_END -> readHttpBody(response)
                        else -> ShelterFetchResult.Error("HTTP $code")
                    }
                }
            } catch (error: IOException) {
                ShelterFetchResult.Error(error.message ?: error.javaClass.simpleName)
            }
        }

        internal fun buildRequest(
            source: ShelterSource,
            previous: ShelterSyncStateEntity?,
            urlOverride: String? = null,
        ): Request =
            Request
                .Builder()
                .url(urlOverride ?: source.downloadUrl)
                .get()
                .apply {
                    if (source.requiresBrowserUserAgent) {
                        header("User-Agent", ShelterDefaults.BROWSER_USER_AGENT)
                        header("Accept", ShelterDefaults.BROWSER_ACCEPT)
                        header("Accept-Language", ShelterDefaults.BROWSER_ACCEPT_LANGUAGE)
                        header("Sec-Fetch-Dest", ShelterDefaults.BROWSER_SEC_FETCH_DEST)
                        header("Sec-Fetch-Mode", ShelterDefaults.BROWSER_SEC_FETCH_MODE)
                        header("Sec-Fetch-Site", ShelterDefaults.BROWSER_SEC_FETCH_SITE)
                    } else {
                        header("User-Agent", ShelterDefaults.APP_USER_AGENT)
                    }
                    previous?.etag?.let { header("If-None-Match", it) }
                    previous?.lastModified?.let { header("If-Modified-Since", it) }
                }.build()

        private fun readHttpBody(response: Response): ShelterFetchResult {
            val contentType = response.header("Content-Type")
            val body = response.body
            val declaredLength = body.contentLength()
            return when {
                ShelterParsers.isHtmlContentType(contentType) -> {
                    ShelterFetchResult.Error("Unexpected HTML response ($contentType)")
                }

                declaredLength > ShelterDefaults.MAX_DOWNLOAD_BYTES -> {
                    ShelterFetchResult.Error(
                        "Payload exceeds ${ShelterDefaults.MAX_DOWNLOAD_BYTES} bytes ($declaredLength)",
                    )
                }

                else -> {
                    val text = body.byteStream().use { readBoundedUtf8(it, ShelterDefaults.MAX_DOWNLOAD_BYTES) }
                    ShelterFetchResult.Downloaded(
                        body = text,
                        etag = response.header("ETag"),
                        lastModified = response.header("Last-Modified"),
                        contentType = contentType,
                    )
                }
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
