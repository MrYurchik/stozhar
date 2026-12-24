package ua.stozhar.core.database.search

import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A WGS84 latitude/longitude rectangle used to pre-filter stored POIs in SQL
 * before the exact geodesic distance is computed.
 */
data class GeoBounds(
    val minLatitude: Double,
    val maxLatitude: Double,
    val minLongitude: Double,
    val maxLongitude: Double,
) {
    init {
        require(minLatitude <= maxLatitude) { "minLatitude must not exceed maxLatitude" }
        require(minLongitude <= maxLongitude) { "minLongitude must not exceed maxLongitude" }
    }

    /** Returns whether [point] lies inside this rectangle (borders inclusive). */
    fun contains(point: GeoPoint): Boolean =
        point.latitude in minLatitude..maxLatitude &&
            point.longitude in minLongitude..maxLongitude
}

/** A POI paired with its geodesic distance from the search center. */
data class PoiDistance(
    val poi: Poi,
    val distanceMeters: Double,
)

/**
 * Geodesic helpers and nearest-POI ranking shared by the map POI layer and
 * place search.
 *
 * Ranking happens in Kotlin over the candidates returned by
 * [ua.stozhar.core.database.dao.PoiDao.findInBounds] so it can be verified on
 * JVM test coordinates without an Android device or SQLite build.
 */
object NearestPoiSearch {
    /** Mean Earth radius used by the haversine formula, in meters. */
    const val EARTH_RADIUS_METERS: Double = 6_371_008.8

    /** Default number of nearest POIs returned by [nearest]. */
    const val DEFAULT_LIMIT: Int = 10

    private const val MIN_COSINE: Double = 1e-6

    /**
     * Great-circle distance between [from] and [to] in meters using the
     * haversine formula. Accurate to well under a meter for POI distances.
     */
    fun haversineMeters(
        from: GeoPoint,
        to: GeoPoint,
    ): Double {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val deltaLat = lat2 - lat1
        val deltaLon = Math.toRadians(to.longitude - from.longitude)
        val sinLat = sin(deltaLat / 2)
        val sinLon = sin(deltaLon / 2)
        val a = sinLat * sinLat + cos(lat1) * cos(lat2) * sinLon * sinLon
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Returns a latitude/longitude rectangle that contains every point within
     * [radiusMeters] of [center], used as an inclusive pre-filter for SQL.
     */
    fun boundingBox(
        center: GeoPoint,
        radiusMeters: Double,
    ): GeoBounds {
        require(radiusMeters >= 0.0 && radiusMeters.isFinite()) {
            "Search radius must be a non-negative finite number"
        }
        val latDelta = Math.toDegrees(radiusMeters / EARTH_RADIUS_METERS)
        val cosLatitude = cos(Math.toRadians(center.latitude)).coerceAtLeast(MIN_COSINE)
        val lonDelta = Math.toDegrees(radiusMeters / (EARTH_RADIUS_METERS * cosLatitude))
        return GeoBounds(
            minLatitude = (center.latitude - latDelta).coerceIn(GeoPoint.MIN_LATITUDE, GeoPoint.MAX_LATITUDE),
            maxLatitude = (center.latitude + latDelta).coerceIn(GeoPoint.MIN_LATITUDE, GeoPoint.MAX_LATITUDE),
            minLongitude = (center.longitude - lonDelta).coerceIn(GeoPoint.MIN_LONGITUDE, GeoPoint.MAX_LONGITUDE),
            maxLongitude = (center.longitude + lonDelta).coerceIn(GeoPoint.MIN_LONGITUDE, GeoPoint.MAX_LONGITUDE),
        )
    }

    /**
     * Ranks [pois] by distance from [center], optionally keeping only
     * [categories] (an empty set means every category) and points within
     * [maxDistanceMeters]. Ties on distance are broken by POI id so results
     * are deterministic.
     */
    fun nearest(
        pois: List<Poi>,
        center: GeoPoint,
        categories: Set<PoiCategory> = emptySet(),
        limit: Int = DEFAULT_LIMIT,
        maxDistanceMeters: Double? = null,
    ): List<PoiDistance> {
        require(limit > 0) { "Nearest POI limit must be positive" }
        if (maxDistanceMeters != null) {
            require(maxDistanceMeters >= 0.0 && maxDistanceMeters.isFinite()) {
                "Maximum distance must be a non-negative finite number"
            }
        }
        return pois
            .asSequence()
            .filter { poi -> categories.isEmpty() || poi.category in categories }
            .map { poi -> PoiDistance(poi = poi, distanceMeters = haversineMeters(center, poi.location)) }
            .filter { candidate -> maxDistanceMeters == null || candidate.distanceMeters <= maxDistanceMeters }
            .sortedWith(compareBy<PoiDistance> { it.distanceMeters }.thenBy { it.poi.id })
            .take(limit)
            .toList()
    }
}
