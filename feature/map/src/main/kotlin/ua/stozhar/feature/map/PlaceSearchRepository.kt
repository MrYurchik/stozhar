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
import ua.stozhar.core.database.dao.SettlementDao
import ua.stozhar.core.database.entity.SettlementEntity
import ua.stozhar.core.database.entity.toModel
import ua.stozhar.core.database.geonames.GeoNamesParser
import ua.stozhar.core.database.search.PoiSearch
import ua.stozhar.core.database.search.SettlementSearch
import ua.stozhar.core.model.GeoPoint
import java.io.File
import java.io.IOException
import java.util.zip.ZipException

/**
 * Offline place search repository combining GeoNames UA settlements, POI
 * names (no address search in MVP), and coordinate parsing (WGS84 / MGRS).
 *
 * All file IO and SQLite work runs on [ioDispatcher]; queries execute 100%
 * offline in airplane mode.
 */
class PlaceSearchRepository(
    private val settlementDao: SettlementDao,
    private val poiDao: PoiDao,
    private val locator: SettlementPackLocator,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val importMutex = Mutex()

    /** Imports `UA.zip` into Room once per archive version; safe to call repeatedly. */
    suspend fun importSettlementsIfNeeded(): SettlementImportStatus =
        importMutex.withLock {
            val pack = locator.findInstalledPack() ?: return@withLock SettlementImportStatus.PackMissing
            val markerValue = markerValue(pack)
            if (readMarker() == markerValue) {
                val existing = withContext(ioDispatcher) { settlementDao.countBySource(PlaceSearchDefaults.SOURCE_ID) }
                if (existing > 0) {
                    return@withLock SettlementImportStatus.Ready(existing)
                }
            }
            try {
                val settlements =
                    withContext(ioDispatcher) {
                        val parsed = GeoNamesParser.readFromZip(pack, PlaceSearchDefaults.SOURCE_ID)
                        settlementDao.replaceBySource(
                            sourceId = PlaceSearchDefaults.SOURCE_ID,
                            settlements = parsed,
                            chunkSize = PlaceSearchDefaults.IMPORT_CHUNK_SIZE,
                        )
                        writeMarker(markerValue)
                        parsed
                    }
                SettlementImportStatus.Ready(settlements.size)
            } catch (error: ZipException) {
                SettlementImportStatus.Error(error.message ?: error.javaClass.simpleName)
            } catch (error: SQLException) {
                SettlementImportStatus.Error(error.message ?: error.javaClass.simpleName)
            } catch (error: IOException) {
                SettlementImportStatus.Error(error.message ?: error.javaClass.simpleName)
            } catch (error: IllegalArgumentException) {
                SettlementImportStatus.Error(error.message ?: error.javaClass.simpleName)
            }
        }

    /**
     * Searches coordinates, settlements, and POI names (never addresses).
     *
     * Results are ordered deterministically: parsed coordinates first (when
     * applicable), then settlements ranked by feature code and population,
     * then POI name matches ranked by BM25.
     */
    suspend fun search(
        query: String,
        settlementLimit: Int = PlaceSearchDefaults.SETTLEMENT_LIMIT,
        poiLimit: Int = PlaceSearchDefaults.POI_LIMIT,
    ): List<PlaceSearchResult> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        val results = ArrayList<PlaceSearchResult>()
        val coordinates = CoordinateSearchParser.parse(trimmed)
        if (coordinates != null) {
            results.add(coordinates)
        } else {
            val settlementQuery = SettlementSearch.query(trimmed, settlementLimit)
            val poiQuery = PoiSearch.queryByName(trimmed, poiLimit)

            withContext(ioDispatcher) {
                if (settlementQuery != null) {
                    settlementDao
                        .search(settlementQuery)
                        .mapTo(results) { entity -> entity.toSearchResult() }
                }
                if (poiQuery != null) {
                    poiDao
                        .search(poiQuery)
                        .mapTo(results) { entity -> PlaceSearchResult.PoiItem(entity.toModel()) }
                }
            }
        }
        return results
    }

    private fun SettlementEntity.toSearchResult(): PlaceSearchResult.Settlement =
        PlaceSearchResult.Settlement(
            id = id,
            name = name,
            featureCode = featureCode,
            admin1Code = admin1Code,
            population = population,
            location = GeoPoint(latitude = latitude, longitude = longitude),
        )

    private fun markerValue(pack: File): String =
        "${pack.length()}:${pack.lastModified()}:${PlaceSearchDefaults.IMPORT_FORMAT_VERSION}"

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

/** Process-wide provider for [PlaceSearchRepository]. */
internal object PlaceSearchRepositoryProvider {
    @Volatile
    private var repository: PlaceSearchRepository? = null

    fun get(context: Context): PlaceSearchRepository {
        val existing = repository
        if (existing != null) return existing
        return synchronized(this) {
            repository ?: run {
                val appContext = context.applicationContext
                val database = StozharDatabase.create(appContext)
                PlaceSearchRepository(
                    settlementDao = database.settlementDao(),
                    poiDao = database.poiDao(),
                    locator = SettlementPackLocator.from(appContext),
                ).also { repository = it }
            }
        }
    }
}
