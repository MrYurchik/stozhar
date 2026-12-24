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
import ua.stozhar.core.model.PoiCategory
import kotlin.math.roundToInt

/** Marker colors per POI category, tuned for the black OLED map theme. */
object PoiCategoryColors {
    private const val COLOR_HOSPITAL = 0xFFE53935.toInt()
    private const val COLOR_PHARMACY = 0xFF43A047.toInt()
    private const val COLOR_DRINKING_WATER = 0xFF1E88E5.toInt()
    private const val COLOR_FUEL = 0xFFFFB300.toInt()
    private const val COLOR_POLICE = 0xFF5C6BC0.toInt()
    private const val COLOR_DSNS = 0xFFFF7043.toInt()
    private const val COLOR_SHELTER = 0xFF26A69A.toInt()
    private const val COLOR_OTHER = 0xFF9E9E9E.toInt()

    /** ARGB color used for a category marker, cluster bubble and filter dot. */
    fun colorFor(category: PoiCategory): Int =
        when (category) {
            PoiCategory.HOSPITAL -> COLOR_HOSPITAL
            PoiCategory.PHARMACY -> COLOR_PHARMACY
            PoiCategory.DRINKING_WATER -> COLOR_DRINKING_WATER
            PoiCategory.FUEL -> COLOR_FUEL
            PoiCategory.POLICE -> COLOR_POLICE
            PoiCategory.DSNS -> COLOR_DSNS
            PoiCategory.SHELTER -> COLOR_SHELTER
            PoiCategory.OTHER -> COLOR_OTHER
        }
}

/**
 * Manages the Mapsforge overlay layer that draws POI markers and cluster
 * bubbles above the base map tiles, and exposes the visible map bounds for
 * viewport queries.
 */
internal class MapPoiOverlayHolder {
    private var attachedMapView: MapView? = null
    private var overlayLayer: PoiOverlayLayer? = null

    /** Called when a POI marker or cluster bubble is tapped. */
    var onPoiTapListener: ((PoiCluster) -> Unit)? = null

    fun attach(
        mapView: MapView,
        density: Float,
    ) {
        detach(mapView)
        attachedMapView = mapView
        val layer =
            PoiOverlayLayer(
                mapView = mapView,
                density = density,
                onClusterTap = { cluster -> onPoiTapListener?.invoke(cluster) },
            )
        overlayLayer = layer
        mapView.layerManager.layers.add(layer)
    }

    fun update(
        clusters: List<PoiCluster>,
        selectedPoiId: String?,
    ) {
        val layer = overlayLayer ?: return
        layer.update(clusters, selectedPoiId)
        attachedMapView?.layerManager?.redrawLayers()
    }

    /** Bounds of the currently visible map area, or `null` when unavailable. */
    fun visibleBounds(): GeoBounds? {
        val box: BoundingBox = attachedMapView?.boundingBox ?: return null
        return if (box.isUsable()) {
            GeoBounds(
                minLatitude = box.minLatitude,
                maxLatitude = box.maxLatitude,
                minLongitude = box.minLongitude,
                maxLongitude = box.maxLongitude,
            )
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

    private fun BoundingBox.isUsable(): Boolean {
        val coordinates = listOf(minLatitude, maxLatitude, minLongitude, maxLongitude)
        return coordinates.all { value -> value.isFinite() } &&
            minLatitude <= maxLatitude &&
            minLongitude <= maxLongitude
    }
}

/**
 * Mapsforge layer drawing category-colored POI markers and numbered cluster
 * bubbles, and resolving taps to the nearest marker within touch tolerance.
 */
private class PoiOverlayLayer(
    private val mapView: MapView,
    density: Float,
    private val onClusterTap: (PoiCluster) -> Unit,
) : Layer() {
    @Volatile
    private var clusters: List<PoiCluster> = emptyList()

    @Volatile
    private var selectedPoiId: String? = null

    private val singleRadiusPx: Int = (SINGLE_RADIUS_DP * density).roundToInt()
    private val clusterRadiusPx: Int = (CLUSTER_RADIUS_DP * density).roundToInt()
    private val selectedRadiusPx: Int = (SELECTED_RING_RADIUS_DP * density).roundToInt()
    private val hitRadiusPx: Double = HIT_RADIUS_DP.toDouble() * density
    private val textSizePx: Float = TEXT_SIZE_SP * density

    private val fillPaint: Paint =
        AndroidGraphicFactory.INSTANCE.createPaint().apply {
            setStyle(Style.FILL)
        }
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
        newClusters: List<PoiCluster>,
        newSelectedPoiId: String?,
    ) {
        clusters = newClusters
        selectedPoiId = newSelectedPoiId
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
        drawClusters(canvas, topLeftPoint, tileSize, zoomLevel)
    }

    override fun onTap(
        tapLatLong: LatLong?,
        layerXY: Point?,
        tapXY: Point?,
    ): Boolean {
        val latLong = tapLatLong ?: return false
        val projection = mapView.mapViewProjection
        val tapPoint = if (tapXY != null) tapXY else projection.toPixels(latLong)
        val hit = findHitCluster(tapPoint, projection)
        if (hit != null) {
            onClusterTap(hit)
        }
        return hit != null
    }

    private fun drawClusters(
        canvas: Canvas,
        topLeft: Point,
        tileSize: Int,
        zoomLevel: Byte,
    ) {
        val current = clusters
        if (current.isEmpty()) return
        val mapSize = MercatorProjection.getMapSize(zoomLevel, tileSize)
        val canvasWidth = canvas.width
        val canvasHeight = canvas.height
        for (cluster in current) {
            val radius = if (cluster.isSingle) singleRadiusPx else clusterRadiusPx
            val x = (MercatorProjection.longitudeToPixelX(cluster.center.longitude, mapSize) - topLeft.x).roundToInt()
            val y = (MercatorProjection.latitudeToPixelY(cluster.center.latitude, mapSize) - topLeft.y).roundToInt()
            if (isOffCanvas(x, y, radius, canvasWidth, canvasHeight)) continue
            fillPaint.color = PoiCategoryColors.colorFor(cluster.dominantCategory)
            canvas.drawCircle(x, y, radius, fillPaint)
            canvas.drawCircle(x, y, radius, ringPaint)
            if (cluster.isSingle) {
                if (cluster.singlePoi?.id == selectedPoiId) {
                    canvas.drawCircle(x, y, selectedRadiusPx, selectionPaint)
                }
            } else {
                val label = cluster.count.toString()
                val baseline = y + (textSizePx * TEXT_BASELINE_FACTOR).roundToInt()
                canvas.drawText(label, x, baseline, textPaint)
            }
        }
    }

    private fun isOffCanvas(
        x: Int,
        y: Int,
        radius: Int,
        width: Int,
        height: Int,
    ): Boolean {
        val horizontallyOutside = x < -radius || x > width + radius
        val verticallyOutside = y < -radius || y > height + radius
        return horizontallyOutside || verticallyOutside
    }

    private fun findHitCluster(
        tapPoint: Point,
        projection: MapViewProjection,
    ): PoiCluster? {
        val current = clusters
        var bestCluster: PoiCluster? = null
        var bestDistance = hitRadiusPx
        // Iterate in reverse: single POIs are last and win ties over clusters.
        for (index in current.indices.reversed()) {
            val cluster = current[index]
            val center = LatLong(cluster.center.latitude, cluster.center.longitude)
            val distance = projection.toPixels(center).distance(tapPoint)
            if (distance <= bestDistance) {
                bestCluster = cluster
                bestDistance = distance
            }
        }
        return bestCluster
    }

    private companion object {
        const val SINGLE_RADIUS_DP = 11f
        const val CLUSTER_RADIUS_DP = 18f
        const val SELECTED_RING_RADIUS_DP = 17f
        const val HIT_RADIUS_DP = 28f
        const val TEXT_SIZE_SP = 13f
        const val RING_STROKE_DP = 2f
        const val SELECTION_STROKE_DP = 3f
        const val TEXT_BASELINE_FACTOR = 0.35f
        const val RING_COLOR = 0xFFFFFFFF.toInt()
        const val SELECTION_COLOR = 0xFFFFC857.toInt()
        const val TEXT_COLOR = 0xFFFFFFFF.toInt()
    }
}
