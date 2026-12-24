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
import org.mapsforge.map.layer.overlay.Circle
import org.mapsforge.map.layer.overlay.FixedPixelCircle
import ua.stozhar.core.model.GeoPoint

/**
 * Manages Mapsforge overlay layers for the live GPS fix (dot + accuracy
 * circle), the manual position pin (for GPS jamming), and tap-to-pin input.
 */
internal class MapPositionOverlayHolder {
    private var attachedMapView: MapView? = null
    private var lastPositionState: PositionState = PositionState()
    private var accuracyCircle: Circle? = null
    private var gpsHalo: FixedPixelCircle? = null
    private var gpsDot: FixedPixelCircle? = null
    private var manualHalo: FixedPixelCircle? = null
    private var manualDot: FixedPixelCircle? = null
    private var tapLayer: ManualPinTapLayer? = null
    private var isManualPinMode: Boolean = false
    var onMapTapListener: ((GeoPoint) -> Unit)? = null

    fun attach(mapView: MapView) {
        detach(mapView)
        attachedMapView = mapView
        val factory = AndroidGraphicFactory.INSTANCE

        val accFill = createFillPaint(factory, COLOR_GPS_ACCURACY_FILL)
        val accStroke = createStrokePaint(factory, COLOR_GPS_ACCURACY_STROKE, ACCURACY_STROKE_WIDTH)
        val gpsHaloFill = createFillPaint(factory, COLOR_MARKER_HALO)
        val gpsDotFill = createFillPaint(factory, COLOR_GPS_DOT)
        val manualHaloFill = createFillPaint(factory, COLOR_MARKER_HALO)
        val manualDotFill = createFillPaint(factory, COLOR_MANUAL_PIN)

        val initial = LatLong(MapDefaults.UkraineCenter.latitude, MapDefaults.UkraineCenter.longitude)
        val newAccuracyCircle =
            Circle(initial, 0f, accFill, accStroke).apply { isVisible = false }
        val newGpsHalo =
            FixedPixelCircle(initial, GPS_HALO_RADIUS_PX, gpsHaloFill, null).apply { isVisible = false }
        val newGpsDot =
            FixedPixelCircle(initial, GPS_DOT_RADIUS_PX, gpsDotFill, null).apply { isVisible = false }
        val newManualHalo =
            FixedPixelCircle(initial, MANUAL_HALO_RADIUS_PX, manualHaloFill, null).apply { isVisible = false }
        val newManualDot =
            FixedPixelCircle(initial, MANUAL_DOT_RADIUS_PX, manualDotFill, null).apply { isVisible = false }
        val newTapLayer =
            ManualPinTapLayer(
                isPinModeActive = { isManualPinMode },
                onPinTap = { point -> onMapTapListener?.invoke(point) },
            )

        accuracyCircle = newAccuracyCircle
        gpsHalo = newGpsHalo
        gpsDot = newGpsDot
        manualHalo = newManualHalo
        manualDot = newManualDot
        tapLayer = newTapLayer

        val layers = mapView.layerManager.layers
        layers.add(newAccuracyCircle)
        layers.add(newGpsHalo)
        layers.add(newGpsDot)
        layers.add(newManualHalo)
        layers.add(newManualDot)
        layers.add(newTapLayer)
        update(lastPositionState)
    }

    fun update(positionState: PositionState) {
        lastPositionState = positionState
        isManualPinMode = positionState.isManualPinMode
        val gpsFix = (positionState.gpsStatus as? GpsStatus.Tracking)?.fix
        val gpsLatLong = gpsFix?.point?.toLatLong()
        val radius = gpsFix?.accuracyMeters

        accuracyCircle?.let { circle ->
            if (gpsLatLong != null && radius != null && radius > 0f) {
                circle.setLatLong(gpsLatLong)
                circle.radius = radius
                circle.isVisible = true
            } else {
                circle.isVisible = false
            }
        }
        updateMarker(gpsHalo, gpsLatLong)
        updateMarker(gpsDot, gpsLatLong)

        val manualLatLong = positionState.manualPosition?.toLatLong()
        updateMarker(manualHalo, manualLatLong)
        updateMarker(manualDot, manualLatLong)

        attachedMapView?.layerManager?.redrawLayers()
    }

    fun detach(mapView: MapView?) {
        val layers = (mapView ?: attachedMapView)?.layerManager?.layers
        listOfNotNull(accuracyCircle, gpsHalo, gpsDot, manualHalo, manualDot, tapLayer).forEach { layer ->
            layers?.remove(layer)
            layer.onDestroy()
        }
        accuracyCircle = null
        gpsHalo = null
        gpsDot = null
        manualHalo = null
        manualDot = null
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

    private fun createStrokePaint(
        factory: AndroidGraphicFactory,
        color: Int,
        width: Float,
    ): Paint =
        factory.createPaint().apply {
            this.color = color
            strokeWidth = width
            setStyle(Style.STROKE)
        }

    private fun GeoPoint.toLatLong(): LatLong = LatLong(latitude, longitude)

    private companion object {
        const val COLOR_GPS_ACCURACY_FILL: Int = 0x332196F3
        const val COLOR_GPS_ACCURACY_STROKE: Int = 0xAA2196F3.toInt()
        const val COLOR_GPS_DOT: Int = 0xFF1E88E5.toInt()
        const val COLOR_MANUAL_PIN: Int = 0xFFFF9800.toInt()
        const val COLOR_MARKER_HALO: Int = 0xFFFFFFFF.toInt()
        const val ACCURACY_STROKE_WIDTH: Float = 2f
        const val GPS_HALO_RADIUS_PX: Float = 11f
        const val GPS_DOT_RADIUS_PX: Float = 8f
        const val MANUAL_HALO_RADIUS_PX: Float = 13f
        const val MANUAL_DOT_RADIUS_PX: Float = 9f
    }
}

/** Transparent layer that intercepts map taps only while manual pin mode is active. */
private class ManualPinTapLayer(
    private val isPinModeActive: () -> Boolean,
    private val onPinTap: (GeoPoint) -> Unit,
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
            if (isPinModeActive() && tapLatLong != null) {
                GeoPoint.ofOrNull(tapLatLong.latitude, tapLatLong.longitude)
            } else {
                null
            }
        if (point != null) {
            onPinTap(point)
            return true
        }
        return false
    }
}
