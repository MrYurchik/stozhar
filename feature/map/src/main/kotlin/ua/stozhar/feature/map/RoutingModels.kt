package ua.stozhar.feature.map

import ua.stozhar.core.model.GeoPoint
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Supported offline routing profiles bundled in `assets/brouter/`. */
enum class RouteProfile(
    val id: String,
    val assetFileName: String,
) {
    /** Walking and hiking profile (`hiking-mountain.brf`, `validForFoot = 1`). */
    FOOT(id = "foot", assetFileName = "hiking-mountain.brf"),

    /** Driving profile (`car-vario.brf`, `validForCars = true`). */
    CAR(id = "car", assetFileName = "car-vario.brf"),
}

/** Which endpoint the user is currently picking on the map. */
enum class RoutePointTarget {
    START,
    END,
}

/** Metadata for a single 5° x 5° BRouter `.rd5` segment covering Ukraine. */
data class BRouterTile(
    val name: String,
    val packId: String,
    val lonBase: Int,
    val latBase: Int,
) {
    /** File name inside the pack directory and BRouter segment directory. */
    val fileName: String get() = "$name.rd5"
}

/**
 * Catalog and coordinate lookup for the 15 BRouter 5° x 5° tiles covering
 * Ukraine, matching `core/sources/src/main/assets/sources.json`.
 */
object BRouterTiles {
    private const val TILE_DEGREES = 5
    private const val UKRAINE_LAT_SOUTH = 40
    private const val UKRAINE_LAT_NORTH = 50
    private const val UKRAINE_LON_WEST = 20
    private const val UKRAINE_LON_EAST = 40

    /** All 15 Ukraine routing tiles matching `sources.json`. */
    val ukraineTiles: List<BRouterTile> =
        (UKRAINE_LAT_NORTH downTo UKRAINE_LAT_SOUTH step TILE_DEGREES).flatMap { latBase ->
            (UKRAINE_LON_WEST..UKRAINE_LON_EAST step TILE_DEGREES).map { lonBase ->
                val name = formatTileName(lonBase = lonBase, latBase = latBase)
                BRouterTile(
                    name = name,
                    packId = "routes-${name.lowercase().replace('_', '-')}",
                    lonBase = lonBase,
                    latBase = latBase,
                )
            }
        }

    private val tilesByName: Map<String, BRouterTile> = ukraineTiles.associateBy { it.name }

    /** Formats a 5° x 5° BRouter tile name such as `E30_N50` or `W5_S10`. */
    fun formatTileName(
        lonBase: Int,
        latBase: Int,
    ): String {
        val lonPart = if (lonBase < 0) "W${-lonBase}" else "E$lonBase"
        val latPart = if (latBase < 0) "S${-latBase}" else "N$latBase"
        return "${lonPart}_$latPart"
    }

    /** Computes the 5° x 5° tile base coordinates for [point]. */
    fun baseCoordinatesFor(point: GeoPoint): Pair<Int, Int> {
        val lonBase = floor(point.longitude / TILE_DEGREES).toInt() * TILE_DEGREES
        val latBase = floor(point.latitude / TILE_DEGREES).toInt() * TILE_DEGREES
        return lonBase to latBase
    }

    /** Returns the canonical BRouter tile name for any WGS84 [point]. */
    fun tileNameFor(point: GeoPoint): String {
        val (lonBase, latBase) = baseCoordinatesFor(point)
        return formatTileName(lonBase = lonBase, latBase = latBase)
    }

    /** Returns the Ukraine [BRouterTile] containing [point], or `null` if outside Ukraine tiles. */
    fun tileFor(point: GeoPoint): BRouterTile? = tilesByName[tileNameFor(point)]

    /** Looks up a Ukraine [BRouterTile] by its canonical name (e.g. `E30_N50`). */
    fun tileForName(name: String): BRouterTile? {
        val normalized = name.removeSuffix(".rd5").uppercase()
        return tilesByName[normalized]
    }

    /**
     * Returns the ordered list of distinct tile names whose 5° x 5° bounding
     * boxes cover the rectangle spanned by [start] and [end].
     */
    fun requiredTileNames(
        start: GeoPoint,
        end: GeoPoint,
    ): List<String> {
        val (startLon, startLat) = baseCoordinatesFor(start)
        val (endLon, endLat) = baseCoordinatesFor(end)
        val minLon = min(startLon, endLon)
        val maxLon = max(startLon, endLon)
        val minLat = min(startLat, endLat)
        val maxLat = max(startLat, endLat)
        val result = mutableListOf<String>()
        var lat = minLat
        while (lat <= maxLat) {
            var lon = minLon
            while (lon <= maxLon) {
                result.add(formatTileName(lonBase = lon, latBase = lat))
                lon += TILE_DEGREES
            }
            lat += TILE_DEGREES
        }
        return result
    }
}

/** Computed offline route returned by [RouteEngine]. */
data class ComputedRoute(
    val profile: RouteProfile,
    val start: GeoPoint,
    val end: GeoPoint,
    val points: List<GeoPoint>,
    val distanceMeters: Double,
    val durationSeconds: Long,
    val ascentMeters: Double,
    val usedTiles: List<String>,
)

/** Lifecycle and result state for an offline route calculation. */
sealed interface RouteStatus {
    data object Idle : RouteStatus

    data object Calculating : RouteStatus

    data class Ready(
        val route: ComputedRoute,
    ) : RouteStatus

    /** One or more required BRouter `.rd5` segments are not installed locally. */
    data class MissingSegment(
        val missingTileNames: List<String>,
        val expectedPaths: List<String>,
    ) : RouteStatus

    data class Error(
        val message: String,
    ) : RouteStatus
}

/** Immutable UI state for offline routing on the Map screen. */
data class RoutingState(
    val profile: RouteProfile = RouteProfile.FOOT,
    val start: GeoPoint? = null,
    val end: GeoPoint? = null,
    val pickTarget: RoutePointTarget? = null,
    val installedTiles: Set<String> = emptySet(),
    val status: RouteStatus = RouteStatus.Idle,
)

/** Shared defaults for embedded BRouter storage and execution. */
object RoutingDefaults {
    /** Bundled assets subdirectory holding `lookups.dat` and `.brf` profiles. */
    const val ASSETS_DIR: String = "brouter"

    /** Internal directory under `<filesDir>/packs/` used for BRouter runtime files. */
    const val BROUTER_DIR_NAME: String = "brouter"

    /** Subdirectory holding extracted profile files and `lookups.dat`. */
    const val PROFILES_DIR_NAME: String = "profiles2"

    /** Subdirectory holding flat symlinked `.rd5` files for `NodesCache`. */
    const val SEGMENTS_DIR_NAME: String = "segments4"

    /** Lookup table file required by BRouter's profile parser. */
    const val LOOKUPS_FILE_NAME: String = "lookups.dat"

    /** Maximum routing engine runtime before aborting (milliseconds). */
    const val MAX_RUNNING_TIME_MS: Long = 30_000L

    /** Zoom level used when focusing on a computed route. */
    const val ROUTE_FOCUS_ZOOM: Int = 12

    /** Bundled asset files extracted into [PROFILES_DIR_NAME]. */
    val BUNDLED_ASSETS: List<String> =
        listOf(
            LOOKUPS_FILE_NAME,
            RouteProfile.FOOT.assetFileName,
            RouteProfile.CAR.assetFileName,
        )
}
