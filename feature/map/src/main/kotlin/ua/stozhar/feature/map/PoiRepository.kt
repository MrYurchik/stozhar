package ua.stozhar.feature.map

import android.content.Context
import android.database.SQLException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ua.stozhar.core.database.StozharDatabase
import ua.stozhar.core.database.dao.PoiDao
import ua.stozhar.core.database.entity.toModel
import ua.stozhar.core.database.poi.MapsforgePoiPackReader
import ua.stozhar.core.database.search.GeoBounds
import ua.stozhar.core.database.search.NearestPoiSearch
import ua.stozhar.core.database.search.PoiDistance
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory
import java.io.File
import java.io.IOException

/** Outcome of preparing the POI layer from the offline pack. */
sealed interface PoiImportOutcome {
    /** POIs are stored locally; [imported] is true when the pack was just read. */
    data class Ready(
        val imported: Boolean,
        val count: Int,
    ) : PoiImportOutcome

    /** The offline POI pack has not been downloaded yet. */
    data object PackMissing : PoiImportOutcome

    /** The pack exists but could not be imported. */
    data class Failed(
        val message: String,
    ) : PoiImportOutcome
}

/**
 * Offline POI data access for the map layer.
 *
 * Reads the downloaded Mapsforge `.poi` pack once (tracked by a marker file
 * holding pack size, modification time and import format version), stores the
 * supported categories in the Room `pois` table, and serves viewport and
 * nearest queries from that table. All database and file work runs on
 * [ioDispatcher]; queries work in airplane mode.
 */
class PoiRepository(
    private val poiDao: PoiDao,
    private val locator: PoiPackLocator,
    private val reader: MapsforgePoiPackReader = MapsforgePoiPackReader(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val importMutex = Mutex()

    /** Imports the POI pack into Room when missing or changed; safe to call repeatedly. */
    suspend fun importIfNeeded(): PoiImportOutcome =
        importMutex.withLock {
            val pack = locator.findInstalledPoiPack() ?: return@withLock PoiImportOutcome.PackMissing
            val markerValue = markerValue(pack)
            if (readMarker() == markerValue) {
                val existing = withContext(ioDispatcher) { poiDao.countBySource(PoiDefaults.SOURCE_ID) }
                if (existing > 0) {
                    return@withLock PoiImportOutcome.Ready(imported = false, count = existing)
                }
            }
            try {
                val result = reader.readPois(pack, PoiDefaults.SOURCE_ID)
                withContext(ioDispatcher) {
                    poiDao.deleteBySource(PoiDefaults.SOURCE_ID)
                    result.pois.chunked(PoiDefaults.IMPORT_CHUNK_SIZE).forEach { chunk ->
                        poiDao.upsertAll(chunk)
                    }
                    writeMarker(markerValue)
                }
                PoiImportOutcome.Ready(imported = true, count = result.pois.size)
            } catch (error: SQLException) {
                PoiImportOutcome.Failed(error.message ?: error.javaClass.simpleName)
            } catch (error: IOException) {
                PoiImportOutcome.Failed(error.message ?: error.javaClass.simpleName)
            } catch (error: IllegalArgumentException) {
                PoiImportOutcome.Failed(error.message ?: error.javaClass.simpleName)
            } catch (error: IllegalStateException) {
                PoiImportOutcome.Failed(error.message ?: error.javaClass.simpleName)
            }
        }

    /** Returns POIs inside [bounds] whose category is enabled, closest to [center] first. */
    suspend fun queryVisible(
        bounds: GeoBounds,
        categories: Set<PoiCategory>,
        center: GeoPoint,
        limit: Int = PoiDefaults.VIEWPORT_LIMIT,
    ): List<Poi> = queryViewport(bounds, categories, center, limit).pois

    /**
     * Like [queryVisible], but also reports whether the viewport holds more
     * POIs than [limit]. One extra row is requested so truncation is detected
     * without counting the whole viewport.
     */
    suspend fun queryViewport(
        bounds: GeoBounds,
        categories: Set<PoiCategory>,
        center: GeoPoint,
        limit: Int = PoiDefaults.VIEWPORT_LIMIT,
    ): PoiViewportResult {
        if (categories.isEmpty() || limit <= 0) return PoiViewportResult(emptyList(), truncated = false)
        val fetchLimit = if (limit == Int.MAX_VALUE) Int.MAX_VALUE else limit + 1
        val entities =
            withContext(ioDispatcher) {
                poiDao.findInBounds(
                    minLatitude = bounds.minLatitude,
                    maxLatitude = bounds.maxLatitude,
                    minLongitude = bounds.minLongitude,
                    maxLongitude = bounds.maxLongitude,
                    centerLatitude = center.latitude,
                    centerLongitude = center.longitude,
                    categories = categoryNames(categories),
                    limit = fetchLimit,
                )
            }
        val truncated = entities.size > limit
        val visible = if (truncated) entities.subList(0, limit) else entities
        return PoiViewportResult(visible.map { entity -> entity.toModel() }, truncated)
    }

    /**
     * Returns the nearest POIs around [center] within [radiusMeters] using
     * SQL bounding-box pre-filtering followed by exact haversine ranking.
     */
    suspend fun nearest(
        center: GeoPoint,
        categories: Set<PoiCategory>,
        radiusMeters: Double = PoiDefaults.NEAREST_RADIUS_METERS,
        limit: Int = PoiDefaults.NEAREST_LIMIT,
    ): List<PoiDistance> {
        if (categories.isEmpty() || limit <= 0) return emptyList()
        val box = NearestPoiSearch.boundingBox(center, radiusMeters)
        val entities =
            withContext(ioDispatcher) {
                poiDao.findInBounds(
                    minLatitude = box.minLatitude,
                    maxLatitude = box.maxLatitude,
                    minLongitude = box.minLongitude,
                    maxLongitude = box.maxLongitude,
                    centerLatitude = center.latitude,
                    centerLongitude = center.longitude,
                    categories = categoryNames(categories),
                    limit = PoiDefaults.NEAREST_CANDIDATE_LIMIT,
                )
            }
        return NearestPoiSearch.nearest(
            pois = entities.map { entity -> entity.toModel() },
            center = center,
            categories = categories,
            limit = limit,
            maxDistanceMeters = radiusMeters,
        )
    }

    /** Number of pack-derived POIs currently stored locally. */
    suspend fun countImported(): Int = withContext(ioDispatcher) { poiDao.countBySource(PoiDefaults.SOURCE_ID) }

    private fun categoryNames(categories: Set<PoiCategory>): List<String> = categories.map { category -> category.name }

    private fun markerValue(pack: File): String =
        "${pack.length()}:${pack.lastModified()}:${PoiDefaults.IMPORT_FORMAT_VERSION}"

    private fun readMarker(): String? =
        locator
            .importMarkerFile()
            .takeIf { it.isFile }
            ?.readText()
            ?.trim()

    private fun writeMarker(value: String) {
        val markerFile = locator.importMarkerFile()
        markerFile.parentFile?.mkdirs()
        markerFile.writeText(value)
    }
}

/**
 * Process-wide provider for [PoiRepository].
 *
 * Avoids reopening the database and re-importing the pack on every map screen
 * composition and keeps [MapScreen] callable from non-Hilt Compose tests.
 */
internal object PoiRepositoryProvider {
    @Volatile
    private var repository: PoiRepository? = null

    fun get(context: Context): PoiRepository {
        val existing = repository
        if (existing != null) return existing
        return synchronized(this) {
            repository ?: run {
                val appContext = context.applicationContext
                val database = StozharDatabase.create(appContext)
                PoiRepository(
                    poiDao = database.poiDao(),
                    locator = PoiPackLocator.from(appContext),
                ).also { repository = it }
            }
        }
    }
}
