package ua.stozhar.feature.map

import org.mapsforge.core.graphics.Canvas
import org.mapsforge.core.graphics.Paint
import org.mapsforge.core.graphics.Style
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rotation
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.android.view.MapView
import org.mapsforge.map.layer.Layer
import ua.stozhar.core.model.GeoPoint
import kotlin.math.hypot

/**
 * Manages Mapsforge overlays for user-saved bookmarks (colored dots with white
 * halo and tap hit-testing) and tap-to-pick mode when creating a new bookmark.
 */
internal class MapBookmarkOverlayHolder {
    private var attachedMapView: MapView? = null
    private var lastState: BookmarkLayerState = BookmarkLayerState()
    private var density: Float = 1f
    private var markerLayer: BookmarkMarkerLayer? = null
    private var tapLayer: BookmarkPickTapLayer? = null
    private var isPickActive: Boolean = false

    var onBookmarkTapListener: ((MapBookmark) -> Unit)? = null
    var onMapTapListener: ((GeoPoint) -> Unit)? = null

    fun attach(
        mapView: MapView,
        density: Float,
    ) {
        detach(mapView)
        attachedMapView = mapView
        this.density = density

        val newMarkerLayer =
            BookmarkMarkerLayer(
                density = density,
                onBookmarkTap = { bookmark -> onBookmarkTapListener?.invoke(bookmark) },
            )
        val newTapLayer =
            BookmarkPickTapLayer(
                isPickActive = { isPickActive },
                onPointTap = { point -> onMapTapListener?.invoke(point) },
            )

        markerLayer = newMarkerLayer
        tapLayer = newTapLayer
        val layers = mapView.layerManager.layers
        layers.add(newMarkerLayer)
        layers.add(newTapLayer)
        update(lastState)
    }

    fun update(state: BookmarkLayerState) {
        lastState = state
        isPickActive = state.isPickingLocation
        markerLayer?.update(
            bookmarks = state.bookmarks,
            selectedId = state.selectedBookmark?.id,
        )
        attachedMapView?.layerManager?.redrawLayers()
    }

    fun detach(mapView: MapView?) {
        val layers = (mapView ?: attachedMapView)?.layerManager?.layers
        listOfNotNull(markerLayer, tapLayer).forEach { layer ->
            layers?.remove(layer)
            layer.onDestroy()
        }
        markerLayer = null
        tapLayer = null
        attachedMapView = null
    }
}

internal class BookmarkMarkerLayer(
    private val density: Float,
    private val onBookmarkTap: (MapBookmark) -> Unit,
) : Layer() {
    @Volatile
    private var bookmarks: List<MapBookmark> = emptyList()

    @Volatile
    private var selectedId: String? = null

    private val haloPaint: Paint =
        AndroidGraphicFactory.INSTANCE.createPaint().apply {
            color = COLOR_HALO
            setStyle(Style.FILL)
        }
    private val fillPaint: Paint =
        AndroidGraphicFactory.INSTANCE.createPaint().apply {
            color = BookmarkCategory.GENERAL.colorArgb
            setStyle(Style.FILL)
        }
    private val strokePaint: Paint =
        AndroidGraphicFactory.INSTANCE.createPaint().apply {
            color = COLOR_SELECTED_RING
            strokeWidth = SELECTED_RING_WIDTH_DP * density
            setStyle(Style.STROKE)
        }

    fun update(
        bookmarks: List<MapBookmark>,
        selectedId: String?,
    ) {
        this.bookmarks = bookmarks
        this.selectedId = selectedId
    }

    override fun draw(
        boundingBox: BoundingBox,
        zoomLevel: Byte,
        canvas: Canvas,
        topLeftPoint: Point,
        rotation: Rotation,
    ) {
        val current = bookmarks
        if (current.isEmpty()) return
        lastZoomLevel = zoomLevel
        val mapSize = MercatorProjection.getMapSize(zoomLevel, displayModel.tileSize)
        val haloRadius = (MARKER_RADIUS_DP + HALO_EXTRA_DP) * density
        val dotRadius = MARKER_RADIUS_DP * density
        val selectedRadius = (MARKER_RADIUS_DP + SELECTED_EXTRA_DP) * density
        val selected = selectedId

        current.forEach { bookmark ->
            if (!boundingBox.contains(bookmark.point.latitude, bookmark.point.longitude)) return@forEach
            val x = (MercatorProjection.longitudeToPixelX(bookmark.point.longitude, mapSize) - topLeftPoint.x).toInt()
            val y = (MercatorProjection.latitudeToPixelY(bookmark.point.latitude, mapSize) - topLeftPoint.y).toInt()
            val isSelected = bookmark.id == selected
            if (isSelected) {
                canvas.drawCircle(x, y, selectedRadius.toInt(), strokePaint)
            }
            canvas.drawCircle(x, y, haloRadius.toInt(), haloPaint)
            fillPaint.color = resolveBookmarkColor(bookmark)
            canvas.drawCircle(x, y, dotRadius.toInt(), fillPaint)
        }
    }

    override fun onTap(
        tapLatLong: LatLong,
        layerXY: Point,
        tapXY: Point,
    ): Boolean {
        val current = bookmarks
        val mapViewZoom = lastZoomLevel
        val best =
            if (current.isNotEmpty() && mapViewZoom != null) {
                findNearestBookmark(tapLatLong, current, mapViewZoom, displayModel.tileSize)
            } else {
                null
            }
        return best?.let {
            onBookmarkTap(it)
            true
        } ?: false
    }

    private fun findNearestBookmark(
        tapLatLong: LatLong,
        current: List<MapBookmark>,
        mapViewZoom: Byte,
        tileSize: Int,
    ): MapBookmark? {
        val hitRadiusPx = HIT_RADIUS_DP * density
        var best: MapBookmark? = null
        var bestDistance = Double.MAX_VALUE
        val mapSize = MercatorProjection.getMapSize(mapViewZoom, tileSize)
        val tapX = MercatorProjection.longitudeToPixelX(tapLatLong.longitude, mapSize)
        val tapY = MercatorProjection.latitudeToPixelY(tapLatLong.latitude, mapSize)
        current.forEach { bookmark ->
            val bx = MercatorProjection.longitudeToPixelX(bookmark.point.longitude, mapSize)
            val by = MercatorProjection.latitudeToPixelY(bookmark.point.latitude, mapSize)
            val dist = hypot(bx - tapX, by - tapY)
            if (dist <= hitRadiusPx && dist < bestDistance) {
                bestDistance = dist
                best = bookmark
            }
        }
        return best
    }

    @Volatile
    private var lastZoomLevel: Byte? = null

    companion object {
        const val COLOR_HALO: Int = 0xFFFFFFFF.toInt()
        const val COLOR_SELECTED_RING: Int = 0xFFFFFFFF.toInt()
        const val MARKER_RADIUS_DP: Float = 8f
        const val HALO_EXTRA_DP: Float = 3f
        const val SELECTED_EXTRA_DP: Float = 6f
        const val SELECTED_RING_WIDTH_DP: Float = 2.5f
        const val HIT_RADIUS_DP: Float = 28f
        private const val HEX_RGB_LENGTH: Int = 6
        private const val HEX_RADIX: Int = 16
        private const val ALPHA_OPAQUE_MASK: Long = 0xFF000000L

        private fun Char.isAsciiHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

        fun resolveBookmarkColor(bookmark: MapBookmark): Int {
            val hex = bookmark.colorHex?.trim()?.removePrefix("#")
            if (hex != null && hex.length == HEX_RGB_LENGTH && hex.all { it.isAsciiHexDigit() }) {
                hex.toLongOrNull(HEX_RADIX)?.let { rgb ->
                    return (ALPHA_OPAQUE_MASK or rgb).toInt()
                }
            }
            return bookmark.category.colorArgb
        }
    }
}

private class BookmarkPickTapLayer(
    private val isPickActive: () -> Boolean,
    private val onPointTap: (GeoPoint) -> Unit,
) : Layer() {
    override fun draw(
        boundingBox: BoundingBox?,
        zoomLevel: Byte,
        canvas: Canvas?,
        topLeftPoint: Point?,
        rotation: Rotation?,
    ) = Unit

    override fun onTap(
        tapLatLong: LatLong?,
        layerXY: Point?,
        tapXY: Point?,
    ): Boolean {
        val point =
            if (isPickActive() && tapLatLong != null) {
                GeoPoint.ofOrNull(tapLatLong.latitude, tapLatLong.longitude)
            } else {
                null
            }
        return if (point != null) {
            onPointTap(point)
            true
        } else {
            false
        }
    }
}
