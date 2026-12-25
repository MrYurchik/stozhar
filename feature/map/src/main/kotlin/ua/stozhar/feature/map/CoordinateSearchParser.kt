package ua.stozhar.feature.map

import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.MgrsConverter

/**
 * Parses offline coordinate queries in WGS84 (decimal degrees, decimal commas,
 * or DMS) and MGRS formats, delegating to [MgrsConverter].
 */
object CoordinateSearchParser {
    private val WHITESPACE = Regex("\\s+")
    private val DECIMAL_COMMA_PAIR = Regex("^([+-]?\\d+,\\d+)\\s+([+-]?\\d+,\\d+)$")

    /**
     * Returns a [PlaceSearchResult.Coordinates] if [input] is a valid WGS84 or
     * MGRS coordinate, or `null` otherwise.
     */
    @Suppress("ReturnCount")
    fun parse(input: String): PlaceSearchResult.Coordinates? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        val mgrsPoint = MgrsConverter.fromMgrsOrNull(trimmed)
        if (mgrsPoint != null) {
            return toResult(mgrsPoint, isMgrsInput = true)
        }

        val wgsPoint = MgrsConverter.parseWgs84OrNull(trimmed) ?: parseDecimalCommaPair(trimmed)
        return wgsPoint?.let { point -> toResult(point, isMgrsInput = false) }
    }

    private fun parseDecimalCommaPair(trimmed: String): GeoPoint? {
        val normalized = trimmed.replace(WHITESPACE, " ")
        val match = DECIMAL_COMMA_PAIR.matchEntire(normalized) ?: return null
        val lat = match.groupValues[1].replace(',', '.')
        val lon = match.groupValues[2].replace(',', '.')
        return MgrsConverter.parseWgs84OrNull("$lat $lon")
    }

    private fun toResult(
        point: GeoPoint,
        isMgrsInput: Boolean,
    ): PlaceSearchResult.Coordinates =
        PlaceSearchResult.Coordinates(
            point = point,
            formattedWgs84 = MgrsConverter.formatWgs84Decimal(point),
            formattedMgrs = MgrsConverter.toMgrsOrNull(point)?.format(spaced = true),
            isMgrsInput = isMgrsInput,
        )
}
