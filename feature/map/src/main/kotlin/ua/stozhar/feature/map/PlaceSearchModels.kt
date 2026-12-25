package ua.stozhar.feature.map

import ua.stozhar.core.database.geonames.GeoNamesParser
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Poi

/** Shared defaults for offline place search (APP-306). */
object PlaceSearchDefaults {
    /** Pack directory id matching `sources.json` (`geonames-settlements-ukraine`). */
    const val PACK_ID = "settlements-ukraine"

    /** Archive file name matching `sources.json`. */
    const val PACK_FILE_NAME = "UA.zip"

    /** Source identifier stored in the Room `settlements` table. */
    const val SOURCE_ID = GeoNamesParser.DEFAULT_SOURCE_ID

    /** Marker file recording the imported archive metadata. */
    const val IMPORT_MARKER_FILE_NAME = ".imported"

    /** Bump to force re-import when parsing or normalization format changes. */
    const val IMPORT_FORMAT_VERSION = 1

    /** Batch size for chunked transactional inserts. */
    const val IMPORT_CHUNK_SIZE = 500

    /** Maximum number of settlement results per query. */
    const val SETTLEMENT_LIMIT = 20

    /** Maximum number of POI name results per query. */
    const val POI_LIMIT = 20

    /** Debounce delay before executing search-as-you-type queries. */
    const val SEARCH_DEBOUNCE_MS = 180L

    /** Target zoom level when jumping to a selected settlement. */
    const val SETTLEMENT_ZOOM = 12

    /** Target zoom level when jumping to a selected POI. */
    const val POI_ZOOM = 16

    /** Target zoom level when jumping to parsed coordinates. */
    const val COORDINATES_ZOOM = 15
}

/** Lifecycle state of importing the offline GeoNames Ukraine dump. */
sealed interface SettlementImportStatus {
    data object Idle : SettlementImportStatus

    data object Importing : SettlementImportStatus

    data class Ready(
        val count: Int,
    ) : SettlementImportStatus

    data object PackMissing : SettlementImportStatus

    data class Error(
        val message: String,
    ) : SettlementImportStatus
}

/** Result row returned by offline place search. */
sealed interface PlaceSearchResult {
    /** Stable key for Compose lists. */
    val stableKey: String

    /** Map camera destination. */
    val location: GeoPoint

    /** Zoom level applied when selecting this result. */
    val targetZoom: Int

    data class Coordinates(
        val point: GeoPoint,
        val formattedWgs84: String,
        val formattedMgrs: String?,
        val isMgrsInput: Boolean,
    ) : PlaceSearchResult {
        override val stableKey: String = "coord:$formattedWgs84"
        override val location: GeoPoint = point
        override val targetZoom: Int = PlaceSearchDefaults.COORDINATES_ZOOM
    }

    data class Settlement(
        val id: Long,
        val name: String,
        val featureCode: String,
        val admin1Code: String,
        val population: Long,
        override val location: GeoPoint,
    ) : PlaceSearchResult {
        override val stableKey: String = "settlement:$id"
        override val targetZoom: Int = PlaceSearchDefaults.SETTLEMENT_ZOOM
    }

    data class PoiItem(
        val poi: Poi,
    ) : PlaceSearchResult {
        override val stableKey: String = "poi:${poi.id}"
        override val location: GeoPoint = poi.location
        override val targetZoom: Int = PlaceSearchDefaults.POI_ZOOM
    }
}

/** Immutable UI state of the offline place search panel. */
data class PlaceSearchState(
    val query: String = "",
    val results: List<PlaceSearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val settlementStatus: SettlementImportStatus = SettlementImportStatus.Idle,
    val lastError: String? = null,
)
