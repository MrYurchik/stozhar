package ua.stozhar.feature.map

import ua.stozhar.core.database.search.PoiDistance
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory

/** Constants shared by the POI layer, pack locator and UI. */
object PoiDefaults {
    /** Pack id matching `sources.json` (`poi-ukraine`). */
    const val PACK_ID: String = "poi-ukraine"

    /** Installed POI pack file name matching `sources.json`. */
    const val PACK_FILE_NAME: String = "ukraine.poi"

    /** Provenance id stored in the `pois.sourceId` column for pack rows. */
    const val SOURCE_ID: String = "mapsforge-poi-ukraine"

    /** Marker file inside the pack directory recording the imported pack version. */
    const val IMPORT_MARKER_FILE_NAME: String = ".poi-import-marker"

    /** Bumped whenever the import mapping changes and rows must be rebuilt. */
    const val IMPORT_FORMAT_VERSION: Int = 1

    /** Maximum number of POIs loaded for the current viewport. */
    const val VIEWPORT_LIMIT: Int = 3_000

    /** Maximum number of nearest POIs fetched for the "nearest" list. */
    const val NEAREST_LIMIT: Int = 10

    /** Number of nearest POIs shown in the filter panel. */
    const val PANEL_NEAREST_LIMIT: Int = 5

    /** Search radius for the nearest POIs around the active position. */
    const val NEAREST_RADIUS_METERS: Double = 50_000.0

    /** Upper bound of candidate rows read before exact nearest ranking. */
    const val NEAREST_CANDIDATE_LIMIT: Int = 500

    /** Delay before reloading viewport POIs while the camera is moving. */
    const val VIEWPORT_DEBOUNCE_MS: Long = 150L

    /** Zoom level used when focusing a selected POI on the map. */
    const val POI_FOCUS_ZOOM: Int = 16

    /** Zoom step applied when tapping a cluster bubble. */
    const val CLUSTER_ZOOM_STEP: Int = 2

    /** Number of POI rows written per database batch during import. */
    const val IMPORT_CHUNK_SIZE: Int = 500

    /** Categories offered by the map filter UI and the layer. */
    val FILTER_CATEGORIES: List<PoiCategory> =
        listOf(
            PoiCategory.HOSPITAL,
            PoiCategory.PHARMACY,
            PoiCategory.DRINKING_WATER,
            PoiCategory.FUEL,
            PoiCategory.POLICE,
            PoiCategory.DSNS,
        )

    /** Default set of enabled categories: every filter category. */
    val FILTER_CATEGORY_SET: Set<PoiCategory> = FILTER_CATEGORIES.toSet()
}

/** Load/import status of the offline POI layer. */
sealed interface PoiLayerStatus {
    /** Import has not started yet. */
    data object Idle : PoiLayerStatus

    /** The POI pack is being read into the local database. */
    data object Importing : PoiLayerStatus

    /** POIs are stored locally and ready to display. */
    data class Ready(
        val importedCount: Int,
    ) : PoiLayerStatus

    /** The offline POI pack has not been downloaded yet. */
    data object PackMissing : PoiLayerStatus

    /** The POI pack could not be read. */
    data class Error(
        val message: String,
    ) : PoiLayerStatus
}

/**
 * Result of a viewport POI query.
 *
 * [truncated] is true when more POIs match the viewport than the query limit
 * allowed to load, so [pois] represents only the nearest-to-center subset and
 * any count derived from it is a lower bound.
 */
data class PoiViewportResult(
    val pois: List<Poi>,
    val truncated: Boolean,
)

/** A cluster of one or more POIs drawn at a single map position. */
data class PoiCluster(
    val pois: List<Poi>,
    val center: GeoPoint,
    val dominantCategory: PoiCategory,
) {
    val count: Int get() = pois.size

    val isSingle: Boolean get() = pois.size == 1

    val singlePoi: Poi? get() = if (isSingle) pois.first() else null
}

/** Immutable state of the POI layer exposed to the map screen. */
data class PoiLayerState(
    val status: PoiLayerStatus = PoiLayerStatus.Idle,
    val isLayerVisible: Boolean = true,
    val enabledCategories: Set<PoiCategory> = PoiDefaults.FILTER_CATEGORY_SET,
    val clusters: List<PoiCluster> = emptyList(),
    val selectedPoi: Poi? = null,
    val nearest: List<PoiDistance> = emptyList(),
    val isViewportTruncated: Boolean = false,
    /**
     * Monotonic counter bumped on every non-null selection, including
     * re-selecting the already-selected POI, so observers can react to the
     * selection action even when [selectedPoi] does not change.
     */
    val selectionEvent: Long = 0L,
) {
    /** Number of POIs represented by the clusters of the current viewport. */
    val visiblePoiCount: Int get() = clusters.sumOf { cluster -> cluster.count }
}
