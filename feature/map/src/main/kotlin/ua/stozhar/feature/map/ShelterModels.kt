package ua.stozhar.feature.map

import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.model.ShelterKind

/** Constants shared by the shelters layer, source sync, deduplicator and UI. */
object ShelterDefaults {
    /** Subdirectory under `<filesDir>/packs/` holding cached shelter snapshots. */
    const val PACKS_SUBDIR: String = "shelters"

    /** Maximum number of shelters loaded for the current viewport. */
    const val VIEWPORT_LIMIT: Int = 3_000

    /** Number of nearest shelters shown inside the shelter panel. */
    const val PANEL_NEAREST_LIMIT: Int = 5

    /** Search radius for nearest shelters around the active position. */
    const val NEAREST_RADIUS_METERS: Double = 50_000.0

    /** Upper bound of candidate rows read before exact nearest ranking. */
    const val NEAREST_CANDIDATE_LIMIT: Int = 500

    /** Delay before reloading viewport shelters while the camera is moving. */
    const val VIEWPORT_DEBOUNCE_MS: Long = 150L

    /** Zoom level used when focusing a selected shelter on the map. */
    const val SHELTER_FOCUS_ZOOM: Int = 16

    /** Zoom step applied when tapping a shelter cluster bubble. */
    const val CLUSTER_ZOOM_STEP: Int = 2

    /** Number of shelter rows written per database batch during import. */
    const val IMPORT_CHUNK_SIZE: Int = 500

    /** Hard download cap (10 MiB) to prevent OOM when reading remote payloads into memory. */
    const val MAX_DOWNLOAD_BYTES: Long = 10L * 1024L * 1024L

    /** Max distance in meters to consider two records with matching address as duplicates. */
    const val DEDUPE_DISTANCE_METERS: Double = 50.0

    /** Tight distance in meters to merge duplicates even when one record has no address. */
    const val DEDUPE_STRICT_DISTANCE_METERS: Double = 15.0

    /** Descriptive User-Agent sent for portals that do not require a desktop browser UA. */
    const val APP_USER_AGENT: String = "Stozhar/1.0 (Android; offline survival map)"

    /** Desktop browser User-Agent required by Lviv and Kyiv open-data portals (403 on bare UA). */
    const val BROWSER_USER_AGENT: String =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    /** Browser-matching Accept header sent alongside [BROWSER_USER_AGENT]. */
    const val BROWSER_ACCEPT: String = "text/csv,application/json,application/geo+json,*/*;q=0.8"

    /** Browser-matching Accept-Language header sent alongside [BROWSER_USER_AGENT]. */
    const val BROWSER_ACCEPT_LANGUAGE: String = "uk-UA,uk;q=0.9,en-US;q=0.8,en;q=0.7"

    /** Fetch metadata header matching a browser data request. */
    const val BROWSER_SEC_FETCH_DEST: String = "empty"

    /** Fetch metadata mode header matching a browser data request. */
    const val BROWSER_SEC_FETCH_MODE: String = "cors"

    /** Fetch metadata site header matching a browser data request. */
    const val BROWSER_SEC_FETCH_SITE: String = "same-origin"

    /** User-facing kinds offered as filter chips in the shelters panel. */
    val FILTER_KINDS: List<ShelterKind> =
        listOf(
            ShelterKind.PROTECTIVE_STRUCTURE,
            ShelterKind.SIMPLE_SHELTER,
            ShelterKind.DUAL_USE,
            ShelterKind.INVINCIBILITY_POINT,
            ShelterKind.MONITORING_SHELTER,
        )

    /** Default set of enabled kinds: all approved shelter kinds. */
    val FILTER_KIND_SET: Set<ShelterKind> = FILTER_KINDS.toSet()
}

/** A shelter paired with its geodesic distance from the active position. */
data class ShelterDistance(
    val shelter: Shelter,
    val distanceMeters: Double,
)

/** Load and update status of the shelters layer. */
sealed interface ShelterLayerStatus {
    /** Initial state before reading the local Room table. */
    data object Idle : ShelterLayerStatus

    /** Reading cached snapshots or fetching allowlisted updates. */
    data object Updating : ShelterLayerStatus

    /** Shelters are stored locally and ready to display offline. */
    data class Ready(
        val totalCount: Int,
        val mergedDuplicateCount: Int = 0,
        val lastUpdateNote: String? = null,
    ) : ShelterLayerStatus

    /** No shelter records are installed locally yet. */
    data object Empty : ShelterLayerStatus

    /** Loading or updating shelter data failed. */
    data class Error(
        val message: String,
    ) : ShelterLayerStatus
}

/** Result of a viewport shelter query. */
data class ShelterViewportResult(
    val shelters: List<Shelter>,
    val truncated: Boolean,
)

/** A cluster of one or more shelters drawn at a single map position. */
data class ShelterCluster(
    val shelters: List<Shelter>,
    val center: GeoPoint,
    val dominantKind: ShelterKind,
) {
    val count: Int get() = shelters.size

    val isSingle: Boolean get() = shelters.size == 1

    val singleShelter: Shelter? get() = if (isSingle) shelters.first() else null
}

/** Summary of one approved source stored locally for display in the shelters panel. */
data class ShelterSourceSummary(
    val sourceId: String,
    val name: String,
    val publisher: String,
    val datasetDate: String,
    val recordCount: Int,
    val isStale: Boolean,
    val isMonitoringSnapshot: Boolean,
    val lastStatus: String? = null,
) {
    /** True when the most recent refresh attempt for this source failed. */
    val isError: Boolean get() = lastStatus?.startsWith(ShelterRepository.STATUS_ERROR_PREFIX) == true

    /** Human-readable error suffix from [lastStatus], or `null` when healthy. */
    val errorReason: String?
        get() =
            lastStatus
                ?.takeIf { isError }
                ?.removePrefix(ShelterRepository.STATUS_ERROR_PREFIX)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
}

/** Immutable state of the shelters layer exposed to the map screen. */
data class ShelterLayerState(
    val status: ShelterLayerStatus = ShelterLayerStatus.Idle,
    val isLayerVisible: Boolean = true,
    val enabledKinds: Set<ShelterKind> = ShelterDefaults.FILTER_KIND_SET,
    val clusters: List<ShelterCluster> = emptyList(),
    val selectedShelter: Shelter? = null,
    val nearest: List<ShelterDistance> = emptyList(),
    val sources: List<ShelterSourceSummary> = emptyList(),
    val isViewportTruncated: Boolean = false,
    val selectionEvent: Long = 0L,
) {
    /** Number of shelters represented by the clusters of the current viewport. */
    val visibleShelterCount: Int get() = clusters.sumOf { cluster -> cluster.count }
}
