package ua.stozhar.feature.map

import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

/**
 * Pure Kotlin grid clustering for POI markers.
 *
 * POIs are grouped into Web-Mercator grid cells whose size in screen pixels is
 * held constant ([GRID_CELL_PX]) at any zoom level, so zooming in naturally
 * splits clusters until individual POIs are shown. Clustering runs off the
 * rendering thread and is unit-tested on JVM.
 */
object PoiClusterer {
    /** Grid cell size in screen pixels at any zoom level. */
    const val GRID_CELL_PX: Int = 56

    /** Mapsforge tile size in pixels. */
    const val DEFAULT_TILE_SIZE_PX: Int = 256

    private const val MIN_ZOOM_LEVEL = 0
    private const val MAX_ZOOM_LEVEL = 22
    private const val FULL_TURN_DEGREES = 360.0
    private const val HALF_TURN_DEGREES = 180.0
    private const val MERCATOR_MAX_LATITUDE = 85.05112877980659

    /** Priority used to pick the color of a mixed cluster. */
    private val DOMINANT_PRIORITY: List<PoiCategory> =
        listOf(
            PoiCategory.HOSPITAL,
            PoiCategory.PHARMACY,
            PoiCategory.DRINKING_WATER,
            PoiCategory.FUEL,
            PoiCategory.POLICE,
            PoiCategory.DSNS,
            PoiCategory.SHELTER,
            PoiCategory.OTHER,
        )

    /**
     * Groups [pois] for the given [zoomLevel]. Multi-POI clusters come first
     * (largest first); single POIs come last so hit-testing can prefer them.
     */
    fun cluster(
        pois: List<Poi>,
        zoomLevel: Int,
        tileSizePx: Int = DEFAULT_TILE_SIZE_PX,
    ): List<PoiCluster> {
        require(tileSizePx > 0) { "Tile size must be positive" }
        if (pois.isEmpty()) return emptyList()
        val zoom = zoomLevel.coerceIn(MIN_ZOOM_LEVEL, MAX_ZOOM_LEVEL)
        val worldSizePx = tileSizePx.toDouble() * 2.0.pow(zoom)
        val cellSize = GRID_CELL_PX / worldSizePx

        val groups = LinkedHashMap<CellKey, MutableList<Poi>>()
        for (poi in pois) {
            val normalizedX = (poi.location.longitude + HALF_TURN_DEGREES) / FULL_TURN_DEGREES
            val normalizedY = normalizedMercatorY(poi.location.latitude)
            val key = CellKey(floor(normalizedX / cellSize).toLong(), floor(normalizedY / cellSize).toLong())
            groups.getOrPut(key) { mutableListOf() }.add(poi)
        }

        val clusters = groups.values.map { members -> toCluster(members) }
        val multi =
            clusters
                .filter { !it.isSingle }
                .sortedWith(
                    compareByDescending<PoiCluster> { it.count }
                        .thenBy { it.center.latitude }
                        .thenBy { it.center.longitude }
                        .thenBy { it.pois.first().id },
                )
        val single =
            clusters
                .filter { it.isSingle }
                .sortedWith(
                    compareBy<PoiCluster> { it.center.latitude }
                        .thenBy { it.center.longitude }
                        .thenBy { it.pois.first().id },
                )
        return multi + single
    }

    private fun toCluster(members: List<Poi>): PoiCluster {
        val sorted = members.sortedBy { it.id }
        val latitude = sorted.sumOf { it.location.latitude } / sorted.size
        val longitude = sorted.sumOf { it.location.longitude } / sorted.size
        return PoiCluster(
            pois = sorted,
            center = GeoPoint(latitude = latitude, longitude = longitude),
            dominantCategory = dominantCategory(sorted),
        )
    }

    private fun dominantCategory(pois: List<Poi>): PoiCategory {
        val counts = LinkedHashMap<PoiCategory, Int>()
        pois.forEach { poi -> counts[poi.category] = (counts[poi.category] ?: 0) + 1 }
        return counts.entries
            .sortedWith(
                compareByDescending<Map.Entry<PoiCategory, Int>> { it.value }
                    .thenBy { entry -> priorityIndex(entry.key) }
                    .thenBy { entry -> entry.key.name },
            ).first()
            .key
    }

    private fun priorityIndex(category: PoiCategory): Int =
        DOMINANT_PRIORITY.indexOf(category).let { index -> if (index < 0) DOMINANT_PRIORITY.size else index }

    private fun normalizedMercatorY(latitude: Double): Double {
        val clamped = latitude.coerceIn(-MERCATOR_MAX_LATITUDE, MERCATOR_MAX_LATITUDE)
        val radians = Math.toRadians(clamped)
        val mercator = ln(tan(radians) + 1.0 / kotlin.math.cos(radians))
        return (1.0 - mercator / PI) / 2.0
    }

    private data class CellKey(
        val x: Long,
        val y: Long,
    )
}
