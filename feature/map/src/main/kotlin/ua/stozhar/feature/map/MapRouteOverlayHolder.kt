package ua.stozhar.feature.map

import org.mapsforge.core.graphics.Canvas
import org.mapsforge.core.graphics.Paint
import org.mapsforge.core.graphics.Style
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rotation
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.android.view.MapView
import org.mapsforge.map.layer.Layer
import org.mapsforge.map.layer.overlay.FixedPixelCircle
import org.mapsforge.map.layer.overlay.Polyline
import ua.stozhar.core.model.GeoPoint

/**
 * Manages Mapsforge overlays for the computed offline route polyline,
 * start/end pins, and tap-to-pick input when choosing route endpoints.
 */
internal class MapRouteOverlayHolder {
    private var attachedMapView: MapView? = null
    private var lastState: RoutingState = RoutingState()
    private var routePolyline: Polyline? = null
    private var startHalo: FixedPixelCircle? = null
    private var startDot: FixedPixelCircle? = null
    private var endHalo: FixedPixelCircle? = null
    private var endDot: FixedPixelCircle? = null
    private var tapLayer: RoutePointTapLayer? = null
    private var isPickActive: Boolean = false
    var onMapTapListener: ((GeoPoint) -> Unit)? = null

    fun attach(mapView: MapView) {
        detach(mapView)
        attachedMapView = mapView
        val factory = AndroidGraphicFactory.INSTANCE

        val linePaint =
            factory.createPaint().apply {
                color = COLOR_ROUTE_LINE
                strokeWidth = ROUTE_STROKE_WIDTH_PX
                setStyle(Style.STROKE)
            }
        val haloFill = createFillPaint(factory, COLOR_MARKER_HALO)
        val startFill = createFillPaint(factory, COLOR_START_MARKER)
        val endFill = createFillPaint(factory, COLOR_END_MARKER)
        val initial = LatLong(MapDefaults.UkraineCenter.latitude, MapDefaults.UkraineCenter.longitude)

        val newPolyline = Polyline(linePaint, factory).apply { isVisible = false }
        val newStartHalo = FixedPixelCircle(initial, HALO_RADIUS_PX, haloFill, null).apply { isVisible = false }
        val newStartDot = FixedPixelCircle(initial, DOT_RADIUS_PX, startFill, null).apply { isVisible = false }
        val newEndHalo = FixedPixelCircle(initial, HALO_RADIUS_PX, haloFill, null).apply { isVisible = false }
        val newEndDot = FixedPixelCircle(initial, DOT_RADIUS_PX, endFill, null).apply { isVisible = false }
        val newTapLayer =
            RoutePointTapLayer(
                isPickActive = { isPickActive },
                onPointTap = { point -> onMapTapListener?.invoke(point) },
            )

        routePolyline = newPolyline
        startHalo = newStartHalo
        startDot = newStartDot
        endHalo = newEndHalo
        endDot = newEndDot
        tapLayer = newTapLayer

        val layers = mapView.layerManager.layers
        layers.add(newPolyline)
        layers.add(newStartHalo)
        layers.add(newStartDot)
        layers.add(newEndHalo)
        layers.add(newEndDot)
        layers.add(newTapLayer)
        update(lastState)
    }

    fun update(routingState: RoutingState) {
        lastState = routingState
        isPickActive = routingState.pickTarget != null

        routePolyline?.let { polyline ->
            val points = (routingState.status as? RouteStatus.Ready)?.route?.points.orEmpty()
            val latLongs = polyline.latLongs
            latLongs.clear()
            if (points.size >= 2) {
                points.forEach { pt -> latLongs.add(LatLong(pt.latitude, pt.longitude)) }
                polyline.isVisible = true
            } else {
                polyline.isVisible = false
            }
        }

        val startLatLong = routingState.start?.let { LatLong(it.latitude, it.longitude) }
        val endLatLong = routingState.end?.let { LatLong(it.latitude, it.longitude) }
        updateMarker(startHalo, startLatLong)
        updateMarker(startDot, startLatLong)
        updateMarker(endHalo, endLatLong)
        updateMarker(endDot, endLatLong)

        attachedMapView?.layerManager?.redrawLayers()
    }

    fun detach(mapView: MapView?) {
        val layers = (mapView ?: attachedMapView)?.layerManager?.layers
        listOfNotNull(routePolyline, startHalo, startDot, endHalo, endDot, tapLayer).forEach { layer ->
            layers?.remove(layer)
            layer.onDestroy()
        }
        routePolyline = null
        startHalo = null
        startDot = null
        endHalo = null
        endDot = null
        tapLayer = null
        attachedMapView = null
    }

    private fun updateMarker(
        marker: FixedPixelCircle?,
        position: LatLong?,
    ) {
        marker?.let {
            if (position != null) {
                it.setLatLong(position)
                it.isVisible = true
            } else {
                it.isVisible = false
            }
        }
    }

    private fun createFillPaint(
        factory: AndroidGraphicFactory,
        color: Int,
    ): Paint =
        factory.createPaint().apply {
            this.color = color
            setStyle(Style.FILL)
        }

    private companion object {
        const val COLOR_ROUTE_LINE: Int = 0xEE00E5FF.toInt()
        const val COLOR_START_MARKER: Int = 0xFF4CAF50.toInt()
        const val COLOR_END_MARKER: Int = 0xFFFF5252.toInt()
        const val COLOR_MARKER_HALO: Int = 0xFFFFFFFF.toInt()
        const val ROUTE_STROKE_WIDTH_PX: Float = 8f
        const val HALO_RADIUS_PX: Float = 12f
        const val DOT_RADIUS_PX: Float = 8f
    }
}

/** Transparent layer that intercepts map taps only while picking a route endpoint. */
private class RoutePointTapLayer(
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
