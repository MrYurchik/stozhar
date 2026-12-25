package ua.stozhar.feature.map

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import org.mapsforge.core.graphics.GraphicFactory
import org.mapsforge.core.model.LatLong
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.android.util.AndroidUtil
import org.mapsforge.map.android.view.MapView
import org.mapsforge.map.datastore.MapDataStore
import org.mapsforge.map.layer.cache.TileCache
import org.mapsforge.map.layer.renderer.TileRendererLayer
import org.mapsforge.map.model.DisplayModel
import org.mapsforge.map.model.MapViewPosition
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
 * [ManagedTileRendererLayer], so rendering works in airplane mode with zero
 * network access. [attachMapView] binds the live [MapView] created by Compose;
 * [release] tears down caches, layers and open file handles.
 */
class MapsforgeMapEngine(
    context: Context,
    override val minZoomLevel: Int = MapDefaults.MIN_ZOOM,
    override val maxZoomLevel: Int = MapDefaults.MAX_ZOOM,
    initialTheme: MapTheme = MapTheme.DARK,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : MapEngine {
    private val appContext: Context = context.applicationContext
    private val layerHolder = MapsforgeLayerHolder()
    internal val positionOverlay = MapPositionOverlayHolder()
    internal val poiOverlay = MapPoiOverlayHolder()
    internal val shelterOverlay = MapShelterOverlayHolder()
    internal val routeOverlay = MapRouteOverlayHolder()
    internal val bookmarkOverlay = MapBookmarkOverlayHolder()
    private val controller =
        MapEngineStateController<MapDataStore>(
            minZoomLevel = minZoomLevel,
            maxZoomLevel = maxZoomLevel,
            initialTheme = initialTheme,
            ioDispatcher = ioDispatcher,
            mainDispatcher = mainDispatcher,
            backend =
                object : MapEngineBackend<MapDataStore> {
                    override fun openMap(mapFile: File) = openMapFile(mapFile)

                    override fun closeHandle(handle: MapDataStore) = handle.close()

                    override fun hasAttachedView(): Boolean = layerHolder.mapView != null

                    override fun attachHandle(
                        handle: MapDataStore,
                        theme: MapTheme,
                    ): MapEngineState.Error? {
                        val view = layerHolder.mapView ?: return null
                        return layerHolder.attachOfflineLayer(appContext, view, handle, theme)
                    }

                    override fun destroyLayer() = layerHolder.destroyLayerAndCache()

                    override fun setCameraCenter(point: GeoPoint) = layerHolder.setCameraCenter(point)

                    override fun setCameraZoom(zoomLevel: Int) = layerHolder.setCameraZoom(zoomLevel)

                    override fun applyTheme(theme: MapTheme) =
                        layerHolder.applyTheme(resolveRenderTheme(appContext, theme))
                },
        )

    override val state: StateFlow<MapEngineState> = controller.state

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
            initialPosition = controller.cameraPosition,
            onPositionChanged = controller::onViewPositionChanged,
        )
        controller.attachActiveMapIfPresent()
        shelterOverlay.attach(view, appContext.resources.displayMetrics.density)
        poiOverlay.attach(view, appContext.resources.displayMetrics.density)
        routeOverlay.attach(view)
        bookmarkOverlay.attach(view, appContext.resources.displayMetrics.density)
        positionOverlay.attach(view)
    }

    /** Detaches the current [MapView] without closing the selected map file path. */
    fun detachMapView() {
        controller.cancelPendingLoad()
        positionOverlay.detach(layerHolder.mapView)
        bookmarkOverlay.detach(layerHolder.mapView)
        routeOverlay.detach(layerHolder.mapView)
        poiOverlay.detach(layerHolder.mapView)
        shelterOverlay.detach(layerHolder.mapView)
        layerHolder.destroyLayerAndCache()
        layerHolder.mapView?.destroyAll()
        layerHolder.mapView = null
    }

    override fun loadMap(mapFile: File) = controller.loadMap(mapFile)

    override fun setCenter(point: GeoPoint) = controller.setCenter(point)

    override fun setZoom(zoomLevel: Int) = controller.setZoom(zoomLevel)

    override fun zoomIn() = controller.setZoom(controller.cameraPosition.zoomLevel + 1)

    override fun zoomOut() = controller.setZoom(controller.cameraPosition.zoomLevel - 1)

    override fun panBy(
        deltaLat: Double,
        deltaLon: Double,
    ) {
        val next = MapDefaults.panClamped(controller.cameraPosition.center, deltaLat, deltaLon)
        controller.setCenter(next)
    }

    override fun setTheme(theme: MapTheme) = controller.setTheme(theme)

    override fun release() {
        detachMapView()
        controller.release()
    }
}

/** Holds mutable Mapsforge layer/cache handles and cleans them up deterministically. */
private class MapsforgeLayerHolder {
    var mapView: MapView? = null
    private var tileCache: TileCache? = null
    private var tileLayer: ManagedTileRendererLayer? = null
    private var mapDataStore: MapDataStore? = null

    fun attachOfflineLayer(
        context: Context,
        view: MapView,
        store: MapDataStore,
        theme: MapTheme,
    ): MapEngineState.Error? {
        destroyLayerAndCache()
        return try {
            val cache =
                AndroidUtil.createTileCache(
                    context,
                    context.cacheDir,
                    TILE_CACHE_ID,
                    view.model.displayModel.tileSize,
                    TILE_CACHE_OVERDRAW_FACTOR,
                    view.model.frameBufferModel.overdrawFactor,
                    true,
                )
            tileCache = cache
            val layer =
                ManagedTileRendererLayer(
                    tileCache = cache,
                    mapDataStore = store,
                    mapViewPosition = view.model.mapViewPosition,
                    graphicFactory = AndroidGraphicFactory.INSTANCE,
                    initialRenderTheme = resolveRenderTheme(context, theme),
                )
            mapDataStore = store
            tileLayer = layer
            // Keep base map tiles at index 0 so position overlays always draw on top.
            view.layerManager.layers.add(0, layer)
            view.layerManager.redrawLayers()
            null
        } catch (error: IOException) {
            cleanupFailedAttach(store)
            error.toEngineError()
        } catch (error: MapFileException) {
            cleanupFailedAttach(store)
            error.toEngineError()
        } catch (error: IllegalArgumentException) {
            cleanupFailedAttach(store)
            error.toEngineError()
        } catch (error: IllegalStateException) {
            cleanupFailedAttach(store)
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
            // TileRendererLayer.onDestroy() decrements RenderThemeFuture and closes mapDataStore.
            currentLayer.onDestroy()
            tileLayer = null
            mapDataStore = null
        } else {
            mapDataStore?.close()
            mapDataStore = null
        }
        tileCache?.destroy()
        tileCache = null
    }

    private fun cleanupFailedAttach(store: MapDataStore) {
        if (tileLayer == null && mapDataStore == null) {
            store.close()
        }
        destroyLayerAndCache()
    }

    private companion object {
        const val TILE_CACHE_ID = "stozhar_map_cache"
        const val TILE_CACHE_OVERDRAW_FACTOR = 1.0f
    }
}

/**
 * [TileRendererLayer] subclass that avoids Mapsforge 0.25.0's wasted initial
 * `RenderThemeFuture` compilation (when `displayModel == null`) and releases
 * the previous `RenderThemeFuture` via `decrementRefCount()` before compiling
 * a replacement theme.
 */
private class ManagedTileRendererLayer(
    tileCache: TileCache,
    mapDataStore: MapDataStore,
    mapViewPosition: MapViewPosition,
    graphicFactory: GraphicFactory,
    private val initialRenderTheme: XmlRenderTheme,
) : TileRendererLayer(tileCache, mapDataStore, mapViewPosition, graphicFactory) {
    private var isDisplayModelAttached = false
    private var hasThemeSet = false

    override fun setDisplayModel(displayModel: DisplayModel?) {
        isDisplayModelAttached = displayModel != null
        super.setDisplayModel(displayModel)
    }

    override fun compileRenderTheme() {
        if (!isDisplayModelAttached) return
        if (!hasThemeSet) {
            hasThemeSet = true
            setXmlRenderTheme(initialRenderTheme)
            return
        }
        renderThemeFuture?.decrementRefCount()
        super.compileRenderTheme()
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

private fun openMapFile(mapFile: File): MapOpenResult<MapDataStore> {
    if (!mapFile.isFile || mapFile.length() <= 0L) {
        return MapOpenResult.Missing(expectedPath = mapFile.absolutePath)
    }
    return try {
        MapOpenResult.Opened(file = mapFile, handle = MapFile(mapFile))
    } catch (error: IOException) {
        MapOpenResult.Failed(error.toEngineError())
    } catch (error: MapFileException) {
        MapOpenResult.Failed(error.toEngineError())
    } catch (error: IllegalArgumentException) {
        MapOpenResult.Failed(error.toEngineError())
    } catch (error: IllegalStateException) {
        MapOpenResult.Failed(error.toEngineError())
    }
}

private fun resolveRenderTheme(
    context: Context,
    theme: MapTheme,
): XmlRenderTheme =
    when (theme) {
        MapTheme.DARK -> StozharDarkRenderTheme(context)
        MapTheme.LIGHT -> MapsforgeThemes.DEFAULT
    }

private fun Throwable.toEngineError(): MapEngineState.Error =
    MapEngineState.Error(
        message = message ?: javaClass.simpleName,
        cause = this,
    )
