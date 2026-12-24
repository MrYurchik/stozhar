package ua.stozhar.feature.map

import kotlinx.coroutines.flow.StateFlow
import ua.stozhar.core.model.GeoPoint
import java.io.File

/** Visual theme applied to offline map tiles. */
enum class MapTheme {
    DARK,
    LIGHT,
}

/** Camera state exposed by a [MapEngine]. */
data class MapCameraPosition(
    val center: GeoPoint,
    val zoomLevel: Int,
)

/** Lifecycle and rendering state reported by a [MapEngine]. */
sealed interface MapEngineState {
    /** Engine has not been asked to load a map yet. */
    data object Idle : MapEngineState

    /** Map file is being opened and validated. */
    data object Loading : MapEngineState

    /** Offline map file is loaded and ready to render. */
    data class Ready(
        val position: MapCameraPosition,
        val mapFilePath: String,
        val theme: MapTheme,
    ) : MapEngineState

    /** Expected offline map file is not present on device. */
    data class MissingMap(
        val expectedPath: String,
    ) : MapEngineState

    /** Opening or rendering the offline map failed. */
    data class Error(
        val message: String,
        val cause: Throwable? = null,
    ) : MapEngineState
}

/**
 * Engine-agnostic contract for offline map rendering.
 *
 * Feature screens and downstream tasks (geolocation, POI, shelters, search,
 * routes, markers) talk to this interface so the underlying Mapsforge engine
 * stays isolated behind a single boundary.
 */
interface MapEngine {
    val state: StateFlow<MapEngineState>
    val minZoomLevel: Int
    val maxZoomLevel: Int

    /** Opens an offline map file from local storage. */
    fun loadMap(mapFile: File)

    /** Moves the camera center to [point] without changing zoom level. */
    fun setCenter(point: GeoPoint)

    /** Sets the zoom level, clamped to [minZoomLevel]..[maxZoomLevel]. */
    fun setZoom(zoomLevel: Int)

    /** Increases the zoom level by one step, clamped to [maxZoomLevel]. */
    fun zoomIn()

    /** Decreases the zoom level by one step, clamped to [minZoomLevel]. */
    fun zoomOut()

    /** Shifts the camera center by the given WGS84 deltas, clamped to valid bounds. */
    fun panBy(
        deltaLat: Double,
        deltaLon: Double,
    )

    /** Switches the map render theme between [MapTheme.DARK] and [MapTheme.LIGHT]. */
    fun setTheme(theme: MapTheme)

    /** Releases native caches, tile layers and open map files. */
    fun release()
}

/** Shared defaults and coordinate clamping helpers for the Ukraine offline map. */
object MapDefaults {
    /** Geographic center of Ukraine (WGS84). */
    val UkraineCenter = GeoPoint(latitude = 49.0275, longitude = 31.4828)

    /** Initial zoom showing Ukraine as a whole. */
    const val DEFAULT_ZOOM: Int = 6

    /** Lowest zoom level allowed by the map UI. */
    const val MIN_ZOOM: Int = 4

    /** Highest zoom level allowed by the map UI. */
    const val MAX_ZOOM: Int = 20

    /** Pack directory id matching `sources.json` and `:core:download`. */
    const val PACK_ID: String = "map-ukraine"

    /** Installed map file name matching `sources.json`. */
    const val MAP_FILE_NAME: String = "ukraine.map"

    /** Directory name under `filesDir` used by `:core:download`. */
    const val PACKS_DIRECTORY: String = "packs"

    /** Clamps [zoomLevel] to `[minZoom, maxZoom]`. */
    fun clampZoom(
        zoomLevel: Int,
        minZoom: Int = MIN_ZOOM,
        maxZoom: Int = MAX_ZOOM,
    ): Int = zoomLevel.coerceIn(minZoom, maxZoom)

    /** Returns a valid [GeoPoint] shifted by [deltaLat] and [deltaLon]. */
    fun panClamped(
        origin: GeoPoint,
        deltaLat: Double,
        deltaLon: Double,
    ): GeoPoint {
        val latitude = (origin.latitude + deltaLat).coerceIn(GeoPoint.MIN_LATITUDE, GeoPoint.MAX_LATITUDE)
        val longitude = (origin.longitude + deltaLon).coerceIn(GeoPoint.MIN_LONGITUDE, GeoPoint.MAX_LONGITUDE)
        return GeoPoint(latitude = latitude, longitude = longitude)
    }
}
