package ua.stozhar.feature.map

import org.mapsforge.core.graphics.Align
import org.mapsforge.core.graphics.Canvas
import org.mapsforge.core.graphics.FontFamily
import org.mapsforge.core.graphics.FontStyle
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
import org.mapsforge.map.util.MapViewProjection
import ua.stozhar.core.database.search.GeoBounds
import ua.stozhar.core.model.ShelterKind
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Marker colors per shelter kind, visually distinct from circular POI dots. */
object ShelterKindColors {
    private const val COLOR_PROTECTIVE = 0xFF00897B.toInt()
    private const val COLOR_SIMPLE = 0xFF26A69A.toInt()
    private const val COLOR_DUAL_USE = 0xFF00ACC1.toInt()
    private const val COLOR_INVINCIBILITY = 0xFFF9A825.toInt()
    private const val COLOR_MONITORING = 0xFF607D8B.toInt()
    private const val COLOR_UNKNOWN = 0xFF78909C.toInt()

    fun colorFor(kind: ShelterKind): Int =
        when (kind) {
            ShelterKind.PROTECTIVE_STRUCTURE -> COLOR_PROTECTIVE
            ShelterKind.SIMPLE_SHELTER -> COLOR_SIMPLE
            ShelterKind.DUAL_USE -> COLOR_DUAL_USE
            ShelterKind.INVINCIBILITY_POINT -> COLOR_INVINCIBILITY
            ShelterKind.MONITORING_SHELTER -> COLOR_MONITORING
            ShelterKind.UNKNOWN -> COLOR_UNKNOWN
        }
}

/**
 * Mapsforge overlay managing diamond-shaped shelter markers and numbered
 * cluster bubbles above the base map tiles.
 */
internal class MapShelterOverlayHolder {
    private var attachedMapView: MapView? = null
    private var overlayLayer: ShelterOverlayLayer? = null

    /** Called when a shelter marker or cluster bubble is tapped. */
    var onShelterTapListener: ((ShelterCluster) -> Unit)? = null

    fun attach(
        mapView: MapView,
        density: Float,
    ) {
        detach(mapView)
        attachedMapView = mapView
        val layer =
            ShelterOverlayLayer(
                mapView = mapView,
                density = density,
                onClusterTap = { cluster -> onShelterTapListener?.invoke(cluster) },
            )
        overlayLayer = layer
        mapView.layerManager.layers.add(layer)
    }

    fun update(
        clusters: List<ShelterCluster>,
        selectedShelterId: String?,
    ) {
        val layer = overlayLayer ?: return
        layer.update(clusters, selectedShelterId)
        attachedMapView?.layerManager?.redrawLayers()
    }

    fun visibleBounds(): GeoBounds? {
        val box: BoundingBox = attachedMapView?.boundingBox ?: return null
        val coords = listOf(box.minLatitude, box.maxLatitude, box.minLongitude, box.maxLongitude)
        val isValid =
            coords.all { it.isFinite() } &&
                box.minLatitude <= box.maxLatitude &&
                box.minLongitude <= box.maxLongitude
        return if (isValid) {
            GeoBounds(box.minLatitude, box.maxLatitude, box.minLongitude, box.maxLongitude)
        } else {
            null
        }
    }

    fun detach(mapView: MapView?) {
        val layer = overlayLayer
        if (layer != null) {
            (mapView ?: attachedMapView)?.layerManager?.layers?.remove(layer)
            layer.onDestroy()
            overlayLayer = null
        }
        attachedMapView = null
    }
}

private class ShelterOverlayLayer(
    private val mapView: MapView,
    density: Float,
    private val onClusterTap: (ShelterCluster) -> Unit,
) : Layer() {
    @Volatile
    private var clusters: List<ShelterCluster> = emptyList()

    @Volatile
    private var selectedShelterId: String? = null

    private val singleHalfPx: Int = (SINGLE_HALF_DP * density).roundToInt()
    private val clusterRadiusPx: Int = (CLUSTER_RADIUS_DP * density).roundToInt()
    private val selectedRadiusPx: Int = (SELECTED_RING_RADIUS_DP * density).roundToInt()
    private val hitRadiusPx: Double = HIT_RADIUS_DP.toDouble() * density
    private val textSizePx: Float = TEXT_SIZE_SP * density

    private val fillPaint: Paint =
        AndroidGraphicFactory.INSTANCE.createPaint().apply { setStyle(Style.FILL) }
    private val ringPaint: Paint =
        AndroidGraphicFactory.INSTANCE.createPaint().apply {
            setStyle(Style.STROKE)
            strokeWidth = RING_STROKE_DP * density
            color = RING_COLOR
        }
    private val selectionPaint: Paint =
        AndroidGraphicFactory.INSTANCE.createPaint().apply {
            setStyle(Style.STROKE)
            strokeWidth = SELECTION_STROKE_DP * density
            color = SELECTION_COLOR
        }
    private val textPaint: Paint =
        AndroidGraphicFactory.INSTANCE.createPaint().apply {
            setStyle(Style.FILL)
            color = TEXT_COLOR
            setTextAlign(Align.CENTER)
            setTextSize(textSizePx)
            setTypeface(FontFamily.DEFAULT, FontStyle.BOLD)
        }

    fun update(
        newClusters: List<ShelterCluster>,
        newSelectedShelterId: String?,
    ) {
        clusters = newClusters
        selectedShelterId = newSelectedShelterId
    }

    override fun draw(
        boundingBox: BoundingBox?,
        zoomLevel: Byte,
        canvas: Canvas?,
        topLeftPoint: Point?,
        rotation: Rotation?,
    ) {
        val tileSize = displayModel?.tileSize
        if (canvas == null || topLeftPoint == null || tileSize == null) return
        val current = clusters
        if (current.isEmpty()) return
        val mapSize = MercatorProjection.getMapSize(zoomLevel, tileSize)
        for (cluster in current) {
            val radius = if (cluster.isSingle) singleHalfPx else clusterRadiusPx
            val x =
                (
                    MercatorProjection.longitudeToPixelX(cluster.center.longitude, mapSize) - topLeftPoint.x
                ).roundToInt()
            val y =
                (
                    MercatorProjection.latitudeToPixelY(cluster.center.latitude, mapSize) - topLeftPoint.y
                ).roundToInt()
            if (isOffScreen(x, y, radius, canvas)) continue
            fillPaint.color = ShelterKindColors.colorFor(cluster.dominantKind)
            if (cluster.isSingle) {
                drawDiamond(canvas, x, y, singleHalfPx)
                if (cluster.singleShelter?.id == selectedShelterId) {
                    canvas.drawCircle(x, y, selectedRadiusPx, selectionPaint)
                }
            } else {
                canvas.drawCircle(x, y, clusterRadiusPx, fillPaint)
                canvas.drawCircle(x, y, clusterRadiusPx, ringPaint)
                val baseline = y + (textSizePx * TEXT_BASELINE_FACTOR).roundToInt()
                canvas.drawText(cluster.count.toString(), x, baseline, textPaint)
            }
        }
    }

    override fun onTap(
        tapLatLong: LatLong?,
        layerXY: Point?,
        tapXY: Point?,
    ): Boolean {
        val latLong = tapLatLong ?: return false
        val projection = mapView.mapViewProjection
        val tapPoint = tapXY ?: projection.toPixels(latLong)
        val hit = findHitCluster(tapPoint, projection)
        if (hit != null) onClusterTap(hit)
        return hit != null
    }

    private fun isOffScreen(
        x: Int,
        y: Int,
        radius: Int,
        canvas: Canvas,
    ): Boolean = x !in -radius..(canvas.width + radius) || y !in -radius..(canvas.height + radius)

    private fun drawDiamond(
        canvas: Canvas,
        cx: Int,
        cy: Int,
        half: Int,
    ) {
        val path = AndroidGraphicFactory.INSTANCE.createPath()
        path.moveTo(cx.toFloat(), (cy - half).toFloat())
        path.lineTo((cx + half).toFloat(), cy.toFloat())
        path.lineTo(cx.toFloat(), (cy + half).toFloat())
        path.lineTo((cx - half).toFloat(), cy.toFloat())
        path.close()
        canvas.drawPath(path, fillPaint)
        canvas.drawPath(path, ringPaint)
    }

    private fun findHitCluster(
        tapPoint: Point,
        projection: MapViewProjection,
    ): ShelterCluster? {
        val current = clusters
        var best: ShelterCluster? = null
        var bestDist = hitRadiusPx
        for (index in current.indices.reversed()) {
            val cluster = current[index]
            val point = projection.toPixels(LatLong(cluster.center.latitude, cluster.center.longitude))
            val dist = hypot(tapPoint.x - point.x, tapPoint.y - point.y)
            if (dist <= bestDist) {
                best = cluster
                bestDist = dist
            }
        }
        return best
    }

    private companion object {
        const val SINGLE_HALF_DP = 10f
        const val CLUSTER_RADIUS_DP = 16f
        const val SELECTED_RING_RADIUS_DP = 15f
        const val HIT_RADIUS_DP = 24
        const val TEXT_SIZE_SP = 12f
        const val TEXT_BASELINE_FACTOR = 0.35f
        const val RING_STROKE_DP = 2f
        const val SELECTION_STROKE_DP = 3f
        const val RING_COLOR = 0xFFFFFFFF.toInt()
        const val SELECTION_COLOR = 0xFFFFEB3B.toInt()
        const val TEXT_COLOR = 0xFFFFFFFF.toInt()
    }
}
