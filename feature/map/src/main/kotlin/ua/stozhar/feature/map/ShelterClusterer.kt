package ua.stozhar.feature.map

import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.model.ShelterKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

/**
 * Pure Kotlin Web-Mercator grid clustering for shelter markers.
 *
 * Groups shelters into screen-space cells of [GRID_CELL_PX] so dense urban
 * datasets remain readable at low zoom levels and expand cleanly when zoomed in.
 */
object ShelterClusterer {
    /** Grid cell size in screen pixels at any zoom level. */
    const val GRID_CELL_PX: Int = 60

    /** Mapsforge tile size in pixels. */
    const val DEFAULT_TILE_SIZE_PX: Int = 256

    private const val MIN_ZOOM_LEVEL = 0
    private const val MAX_ZOOM_LEVEL = 22
    private const val FULL_TURN_DEGREES = 360.0
    private const val HALF_TURN_DEGREES = 180.0
    private const val MERCATOR_MAX_LATITUDE = 85.05112877980659

    private val DOMINANT_PRIORITY: List<ShelterKind> =
        listOf(
            ShelterKind.PROTECTIVE_STRUCTURE,
            ShelterKind.DUAL_USE,
            ShelterKind.SIMPLE_SHELTER,
            ShelterKind.INVINCIBILITY_POINT,
            ShelterKind.MONITORING_SHELTER,
            ShelterKind.UNKNOWN,
        )

    /**
     * Groups [shelters] for [zoomLevel]. Multi-shelter clusters come first and
     * single shelters come last so hit-testing prefers individual pins.
     */
    fun cluster(
        shelters: List<Shelter>,
        zoomLevel: Int,
        tileSizePx: Int = DEFAULT_TILE_SIZE_PX,
    ): List<ShelterCluster> {
        require(tileSizePx > 0) { "Tile size must be positive" }
        if (shelters.isEmpty()) return emptyList()
        val zoom = zoomLevel.coerceIn(MIN_ZOOM_LEVEL, MAX_ZOOM_LEVEL)
        val worldSizePx = tileSizePx.toDouble() * 2.0.pow(zoom)
        val cellSize = GRID_CELL_PX / worldSizePx

        val groups = LinkedHashMap<CellKey, MutableList<Shelter>>()
        for (shelter in shelters) {
            val normalizedX = (shelter.location.longitude + HALF_TURN_DEGREES) / FULL_TURN_DEGREES
            val normalizedY = normalizedMercatorY(shelter.location.latitude)
            val key = CellKey(floor(normalizedX / cellSize).toLong(), floor(normalizedY / cellSize).toLong())
            groups.getOrPut(key) { mutableListOf() }.add(shelter)
        }

        val clusters = groups.values.map { members -> toCluster(members) }
        val multi =
            clusters
                .filter { !it.isSingle }
                .sortedWith(
                    compareByDescending<ShelterCluster> { it.count }
                        .thenBy { it.center.latitude }
                        .thenBy { it.center.longitude }
                        .thenBy { it.shelters.first().id },
                )
        val single =
            clusters
                .filter { it.isSingle }
                .sortedWith(
                    compareBy<ShelterCluster> { it.center.latitude }
                        .thenBy { it.center.longitude }
                        .thenBy { it.shelters.first().id },
                )
        return multi + single
    }

    private fun toCluster(members: List<Shelter>): ShelterCluster {
        val sorted = members.sortedBy { it.id }
        val latitude = sorted.sumOf { it.location.latitude } / sorted.size
        val longitude = sorted.sumOf { it.location.longitude } / sorted.size
        return ShelterCluster(
            shelters = sorted,
            center = GeoPoint(latitude = latitude, longitude = longitude),
            dominantKind = dominantKind(sorted),
        )
    }

    private fun dominantKind(shelters: List<Shelter>): ShelterKind {
        val counts = LinkedHashMap<ShelterKind, Int>()
        shelters.forEach { shelter -> counts[shelter.kind] = (counts[shelter.kind] ?: 0) + 1 }
        return counts.entries
            .sortedWith(
                compareByDescending<Map.Entry<ShelterKind, Int>> { it.value }
                    .thenBy { entry -> priorityIndex(entry.key) }
                    .thenBy { entry -> entry.key.name },
            ).first()
            .key
    }

    private fun priorityIndex(kind: ShelterKind): Int =
        DOMINANT_PRIORITY.indexOf(kind).let { index -> if (index < 0) DOMINANT_PRIORITY.size else index }

    private fun normalizedMercatorY(latitude: Double): Double {
        val clamped = latitude.coerceIn(-MERCATOR_MAX_LATITUDE, MERCATOR_MAX_LATITUDE)
        val radians = Math.toRadians(clamped)
        val mercator = ln(tan(radians) + 1.0 / cos(radians))
        return (1.0 - mercator / PI) / 2.0
    }

    private data class CellKey(
        val x: Long,
        val y: Long,
    )
}
