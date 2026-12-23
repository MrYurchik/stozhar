package ua.stozhar.core.model

/**
 * A WGS84 coordinate pair.
 *
 * Values are validated at construction time, so any [GeoPoint] instance is a
 * valid latitude/longitude pair that can be passed to map and routing code.
 */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
) {
    init {
        require(isValidLatitude(latitude)) {
            "Latitude must be within [${GeoPoint.MIN_LATITUDE}, ${GeoPoint.MAX_LATITUDE}] degrees"
        }
        require(isValidLongitude(longitude)) {
            "Longitude must be within [${GeoPoint.MIN_LONGITUDE}, ${GeoPoint.MAX_LONGITUDE}] degrees"
        }
    }

    companion object {
        const val MIN_LATITUDE: Double = -90.0
        const val MAX_LATITUDE: Double = 90.0
        const val MIN_LONGITUDE: Double = -180.0
        const val MAX_LONGITUDE: Double = 180.0

        /** Returns whether [latitude] is a finite value within the WGS84 range. */
        fun isValidLatitude(latitude: Double): Boolean = latitude.isFinite() && latitude in MIN_LATITUDE..MAX_LATITUDE

        /** Returns whether [longitude] is a finite value within the WGS84 range. */
        fun isValidLongitude(longitude: Double): Boolean =
            longitude.isFinite() && longitude in MIN_LONGITUDE..MAX_LONGITUDE

        /**
         * Creates a point from external data, returning `null` instead of
         * throwing when the coordinate is out of range or not a number.
         */
        fun ofOrNull(
            latitude: Double,
            longitude: Double,
        ): GeoPoint? =
            if (isValidLatitude(latitude) && isValidLongitude(longitude)) {
                GeoPoint(latitude, longitude)
            } else {
                null
            }
    }
}
