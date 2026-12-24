package ua.stozhar.feature.map

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.mapsforge.core.model.LatLong
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.android.util.AndroidUtil
import org.mapsforge.map.android.view.MapView
import org.mapsforge.map.datastore.MapDataStore
import org.mapsforge.map.layer.cache.TileCache
import org.mapsforge.map.layer.renderer.TileRendererLayer
import org.mapsforge.map.reader.MapFile
import org.mapsforge.map.reader.header.MapFileException
import org.mapsforge.map.rendertheme.XmlRenderTheme
import org.mapsforge.map.rendertheme.internal.MapsforgeThemes
import ua.stozhar.core.model.GeoPoint
import java.io.File
import java.io.IOException

/**
 * Offline-only Mapsforge implementation of [MapEngine].
 *
 * Reads tiles strictly from a local `.map` file on disk via [MapFile] and
 * [TileRendererLayer], so rendering works in airplane mode with zero network
 * access. [attachMapView] binds the live [MapView] created by Compose;
 * [release] tears down caches, layers and open file handles.
 */
class MapsforgeMapEngine(
    context: Context,
    override val minZoomLevel: Int = MapDefaults.MIN_ZOOM,
    override val maxZoomLevel: Int = MapDefaults.MAX_ZOOM,
    initialTheme: MapTheme = MapTheme.DARK,
) : MapEngine {
    private val appContext: Context = context.applicationContext
    private val _state = MutableStateFlow<MapEngineState>(MapEngineState.Idle)
    override val state: StateFlow<MapEngineState> = _state.asStateFlow()

    private var currentTheme: MapTheme = initialTheme
    private var currentPosition: MapCameraPosition =
        MapCameraPosition(center = MapDefaults.UkraineCenter, zoomLevel = MapDefaults.DEFAULT_ZOOM)
    private var activeMapFile: File? = null
    private val layerHolder = MapsforgeLayerHolder()

    init {
        AndroidGraphicFactory.createInstance(appContext)
    }

    /** Attaches the Compose-hosted [MapView] and renders the loaded map, if any. */
    fun attachMapView(view: MapView) {
        if (layerHolder.mapView === view) return
        detachMapView()
        layerHolder.mapView = view
        configureMapView(
            view = view,
            minZoomLevel = minZoomLevel,
            maxZoomLevel = maxZoomLevel,
            initialPosition = currentPosition,
            onPositionChanged = { safePoint, clampedZoom ->
                if (safePoint != currentPosition.center || clampedZoom != currentPosition.zoomLevel) {
                    currentPosition = MapCameraPosition(center = safePoint, zoomLevel = clampedZoom)
                    activeMapFile?.let { file -> _state.value = readyState(file, currentPosition, currentTheme) }
                }
            },
        )
        activeMapFile?.let { file ->
            val error = layerHolder.attachOfflineLayer(appContext, view, file, currentTheme)
            if (error != null) _state.value = error
        }
    }

    /** Detaches the current [MapView] without closing the selected map file path. */
    fun detachMapView() {
        layerHolder.destroyLayerAndCache()
        layerHolder.mapView?.destroyAll()
        layerHolder.mapView = null
    }

    override fun loadMap(mapFile: File) {
        _state.value = MapEngineState.Loading
        if (!mapFile.isFile || mapFile.length() <= 0L) {
            activeMapFile = null
            layerHolder.destroyLayerAndCache()
            _state.value = MapEngineState.MissingMap(expectedPath = mapFile.absolutePath)
            return
        }

        val validationError = validateMapFileHeader(mapFile)
        if (validationError != null) {
            activeMapFile = null
            layerHolder.destroyLayerAndCache()
            _state.value = validationError
            return
        }

        activeMapFile = mapFile
        currentPosition =
            currentPosition.copy(
                zoomLevel = MapDefaults.clampZoom(currentPosition.zoomLevel, minZoomLevel, maxZoomLevel),
            )
        _state.value = readyState(mapFile, currentPosition, currentTheme)
        layerHolder.mapView?.let { view ->
            val error = layerHolder.attachOfflineLayer(appContext, view, mapFile, currentTheme)
            if (error != null) _state.value = error
        }
    }

    override fun setCenter(point: GeoPoint) {
        currentPosition = currentPosition.copy(center = point)
        layerHolder.setCameraCenter(point)
        activeMapFile?.let { file -> _state.value = readyState(file, currentPosition, currentTheme) }
    }

    override fun setZoom(zoomLevel: Int) {
        val clamped = MapDefaults.clampZoom(zoomLevel, minZoomLevel, maxZoomLevel)
        currentPosition = currentPosition.copy(zoomLevel = clamped)
        layerHolder.setCameraZoom(clamped)
        activeMapFile?.let { file -> _state.value = readyState(file, currentPosition, currentTheme) }
    }

    override fun zoomIn() {
        setZoom(currentPosition.zoomLevel + 1)
    }

    override fun zoomOut() {
        setZoom(currentPosition.zoomLevel - 1)
    }

    override fun panBy(
        deltaLat: Double,
        deltaLon: Double,
    ) {
        val next = MapDefaults.panClamped(currentPosition.center, deltaLat, deltaLon)
        setCenter(next)
    }

    override fun setTheme(theme: MapTheme) {
        if (currentTheme == theme) return
        currentTheme = theme
        layerHolder.applyTheme(resolveRenderTheme(appContext, theme))
        activeMapFile?.let { file -> _state.value = readyState(file, currentPosition, currentTheme) }
    }

    override fun release() {
        detachMapView()
        activeMapFile = null
        _state.value = MapEngineState.Idle
    }
}

/** Holds mutable Mapsforge layer/cache handles and cleans them up deterministically. */
private class MapsforgeLayerHolder {
    var mapView: MapView? = null
    private var tileCache: TileCache? = null
    private var tileLayer: TileRendererLayer? = null
    private var mapDataStore: MapDataStore? = null

    fun attachOfflineLayer(
        context: Context,
        view: MapView,
        mapFile: File,
        theme: MapTheme,
    ): MapEngineState.Error? {
        destroyLayerAndCache()
        return try {
            val store = MapFile(mapFile)
            val cache =
                AndroidUtil.createTileCache(
                    context,
                    TILE_CACHE_ID,
                    view.model.displayModel.tileSize,
                    TILE_CACHE_OVERDRAW_FACTOR,
                    view.model.frameBufferModel.overdrawFactor,
                )
            val layer =
                TileRendererLayer(
                    cache,
                    store,
                    view.model.mapViewPosition,
                    AndroidGraphicFactory.INSTANCE,
                ).apply {
                    setXmlRenderTheme(resolveRenderTheme(context, theme))
                }
            mapDataStore = store
            tileCache = cache
            tileLayer = layer
            view.layerManager.layers.add(layer)
            view.layerManager.redrawLayers()
            null
        } catch (error: IOException) {
            destroyLayerAndCache()
            error.toEngineError()
        } catch (error: MapFileException) {
            destroyLayerAndCache()
            error.toEngineError()
        } catch (error: IllegalArgumentException) {
            destroyLayerAndCache()
            error.toEngineError()
        } catch (error: IllegalStateException) {
            destroyLayerAndCache()
            error.toEngineError()
        }
    }

    fun setCameraCenter(point: GeoPoint) {
        mapView?.let { view ->
            view.model.mapViewPosition.center = LatLong(point.latitude, point.longitude)
        }
    }

    fun setCameraZoom(zoomLevel: Int) {
        mapView?.let { view ->
            view.model.mapViewPosition.zoomLevel = zoomLevel.toByte()
        }
    }

    fun applyTheme(renderTheme: XmlRenderTheme) {
        tileLayer?.setXmlRenderTheme(renderTheme)
        tileCache?.purge()
        mapView?.layerManager?.redrawLayers()
    }

    fun destroyLayerAndCache() {
        val currentLayer = tileLayer
        if (currentLayer != null) {
            mapView?.layerManager?.layers?.remove(currentLayer)
            currentLayer.onDestroy()
            tileLayer = null
        }
        tileCache?.destroy()
        tileCache = null
        mapDataStore?.close()
        mapDataStore = null
    }

    private companion object {
        const val TILE_CACHE_ID = "stozhar_map_cache"
        const val TILE_CACHE_OVERDRAW_FACTOR = 1.0f
    }
}

private fun configureMapView(
    view: MapView,
    minZoomLevel: Int,
    maxZoomLevel: Int,
    initialPosition: MapCameraPosition,
    onPositionChanged: (GeoPoint, Int) -> Unit,
) {
    view.isClickable = true
    view.mapScaleBar.isVisible = true
    view.setBuiltInZoomControls(false)
    val positionModel = view.model.mapViewPosition
    positionModel.zoomLevelMin = minZoomLevel.toByte()
    positionModel.zoomLevelMax = maxZoomLevel.toByte()
    positionModel.center = LatLong(initialPosition.center.latitude, initialPosition.center.longitude)
    positionModel.zoomLevel = initialPosition.zoomLevel.toByte()
    positionModel.addObserver {
        val liveCenter = positionModel.center
        val liveZoom = positionModel.zoomLevel.toInt()
        val safePoint = GeoPoint.ofOrNull(liveCenter.latitude, liveCenter.longitude) ?: return@addObserver
        val clampedZoom = MapDefaults.clampZoom(liveZoom, minZoomLevel, maxZoomLevel)
        onPositionChanged(safePoint, clampedZoom)
    }
}

private fun validateMapFileHeader(mapFile: File): MapEngineState.Error? =
    try {
        val probeStore = MapFile(mapFile)
        probeStore.close()
        null
    } catch (error: IOException) {
        error.toEngineError()
    } catch (error: MapFileException) {
        error.toEngineError()
    } catch (error: IllegalArgumentException) {
        error.toEngineError()
    } catch (error: IllegalStateException) {
        error.toEngineError()
    }

private fun resolveRenderTheme(
    context: Context,
    theme: MapTheme,
): XmlRenderTheme =
    when (theme) {
        MapTheme.DARK -> StozharDarkRenderTheme(context)
        MapTheme.LIGHT -> MapsforgeThemes.DEFAULT
    }

private fun readyState(
    mapFile: File,
    position: MapCameraPosition,
    theme: MapTheme,
): MapEngineState.Ready =
    MapEngineState.Ready(
        position = position,
        mapFilePath = mapFile.absolutePath,
        theme = theme,
    )

private fun Throwable.toEngineError(): MapEngineState.Error =
    MapEngineState.Error(
        message = message ?: javaClass.simpleName,
        cause = this,
    )
