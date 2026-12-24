@file:Suppress("MagicNumber")

package ua.stozhar.core.model

import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Parsed Military Grid Reference System (MGRS) coordinate on the WGS84 ellipsoid.
 *
 * Supports the UTM latitude range `[-80.0, 84.0)` (bands `C` through `X`,
 * omitting `I` and `O`). Polar UPS zones (`A`, `B`, `Y`, `Z`) are not covered.
 */
data class MgrsCoordinate(
    val zone: Int,
    val latitudeBand: Char,
    val gridSquare: String,
    val easting: Int,
    val northing: Int,
    val precision: Int,
) {
    init {
        require(zone in MIN_ZONE..MAX_ZONE) { "UTM zone must be in [$MIN_ZONE, $MAX_ZONE], got $zone" }
        require(latitudeBand in LATITUDE_BANDS) { "Unsupported latitude band: $latitudeBand" }
        require(gridSquare.length == 2) { "Grid square ID must be 2 letters, got '$gridSquare'" }
        require(precision in 0..MAX_PRECISION) { "Precision must be in [0, $MAX_PRECISION], got $precision" }
    }

    /**
     * Canonical spaced representation, e.g. `36U UA 24234 90456`.
     */
    fun format(spaced: Boolean = true): String {
        val sep = if (spaced) " " else ""
        if (precision == 0) {
            return "$zone$latitudeBand$sep$gridSquare"
        }
        val eStr = easting.toString().padStart(precision, '0')
        val nStr = northing.toString().padStart(precision, '0')
        return "$zone$latitudeBand$sep$gridSquare$sep$eStr$sep$nStr"
    }

    override fun toString(): String = format(spaced = true)

    companion object {
        const val MIN_ZONE: Int = 1
        const val MAX_ZONE: Int = 60
        const val MAX_PRECISION: Int = 5
        const val LATITUDE_BANDS: String = "CDEFGHJKLMNPQRSTUVWX"
    }
}

/**
 * Pure Kotlin WGS84 <-> MGRS converter and coordinate formatter/parser.
 *
 * Uses the standard WGS84 ellipsoid and transverse Mercator (UTM) series
 * expansion (Snyder, USGS Professional Paper 1395), accurate to sub-centimeter
 * level within each 6-degree UTM zone. Handles the Norway (`32V`) and Svalbard
 * (`31X`/`33X`/`35X`/`37X`) UTM zone exceptions.
 */
object MgrsConverter {
    const val MIN_UTM_LATITUDE: Double = -80.0
    const val MAX_UTM_LATITUDE: Double = 84.0

    private const val DEFAULT_DECIMAL_PLACES = 5
    private const val SQUARE_SIZE_M = 100_000L
    private const val EVEN_ZONE_ROW_OFFSET = 5
    private const val ROW_LETTER_COUNT = 20
    private const val MAX_COLUMN_INDEX = 8
    private const val BAND_HEIGHT_DEG = 8.0

    private val COLUMN_LETTER_SETS = arrayOf("ABCDEFGH", "JKLMNPQR", "STUVWXYZ")
    private const val ROW_LETTERS = "ABCDEFGHJKLMNPQRSTUV"

    private val MGRS_REGEX = Regex("^(\\d{1,2})([C-HJ-NP-X])([A-HJ-NP-Z])([A-HJ-NP-V])(\\d*)$")
    private val HEMISPHERE_NUMBER_REGEX = Regex("^([NSWE]?)\\s*([+-]?\\d+(?:\\.\\d+)?)\\s*°?\\s*([NSWE]?)$")
    private val WHITESPACE_REGEX = Regex("\\s+")

    /**
     * Returns whether [latitude] lies within the UTM/MGRS latitude band range `[-80, 84)`.
     */
    fun isSupportedLatitude(latitude: Double): Boolean =
        latitude.isFinite() && latitude >= MIN_UTM_LATITUDE && latitude < MAX_UTM_LATITUDE

    /**
     * Computes the UTM zone number for [latitude] and [longitude], applying
     * the Norway (`32V`) and Svalbard (`31X`/`33X`/`35X`/`37X`) exceptions.
     */
    fun computeUtmZone(
        latitude: Double,
        longitude: Double,
    ): Int = UtmProjection.computeUtmZone(latitude, longitude)

    /**
     * Converts a WGS84 [point] to an [MgrsCoordinate] at the given [precision] (0..5).
     *
     * Coordinates are truncated (floored) into their containing grid square per MGRS rules.
     *
     * @throws IllegalArgumentException if latitude is outside `[-80, 84)` or precision is outside `0..5`.
     */
    fun toMgrs(
        point: GeoPoint,
        precision: Int = MgrsCoordinate.MAX_PRECISION,
    ): MgrsCoordinate {
        require(isSupportedLatitude(point.latitude)) {
            "Latitude must be within [$MIN_UTM_LATITUDE, $MAX_UTM_LATITUDE) for MGRS, got ${point.latitude}"
        }
        require(precision in 0..MgrsCoordinate.MAX_PRECISION) {
            "Precision must be within [0, ${MgrsCoordinate.MAX_PRECISION}], got $precision"
        }

        val lonNorm = UtmProjection.normalizeLongitude(point.longitude)
        val zone = UtmProjection.computeUtmZone(point.latitude, lonNorm)
        val band = UtmProjection.computeLatitudeBand(point.latitude)
        val utm = UtmProjection.latLonToUtm(point.latitude, lonNorm, zone)

        val eastingMeters = floor(utm.easting).toLong()
        val northingMeters = floor(utm.northing).toLong()

        val colIndex = (eastingMeters / SQUARE_SIZE_M).toInt()
        require(colIndex in 1..MAX_COLUMN_INDEX) {
            "Computed UTM easting out of MGRS grid bounds: ${utm.easting}"
        }
        val colSet = COLUMN_LETTER_SETS[(zone - 1) % COLUMN_LETTER_SETS.size]
        val colLetter = colSet[colIndex - 1]

        val rowBase = if (zone % 2 == 0) EVEN_ZONE_ROW_OFFSET else 0
        val rowIndex = ((northingMeters / SQUARE_SIZE_M).toInt() + rowBase) % ROW_LETTER_COUNT
        val rowLetter = ROW_LETTERS[rowIndex]

        val scale = 10.0.pow(MgrsCoordinate.MAX_PRECISION - precision).toLong()
        val localEasting = ((eastingMeters % SQUARE_SIZE_M) / scale).toInt()
        val localNorthing = ((northingMeters % SQUARE_SIZE_M) / scale).toInt()

        return MgrsCoordinate(
            zone = zone,
            latitudeBand = band,
            gridSquare = "$colLetter$rowLetter",
            easting = localEasting,
            northing = localNorthing,
            precision = precision,
        )
    }

    /**
     * Null-safe wrapper around [toMgrs] for polar or out-of-range coordinates.
     */
    fun toMgrsOrNull(
        point: GeoPoint,
        precision: Int = MgrsCoordinate.MAX_PRECISION,
    ): MgrsCoordinate? =
        if (isSupportedLatitude(point.latitude) && precision in 0..MgrsCoordinate.MAX_PRECISION) {
            toMgrs(point, precision)
        } else {
            null
        }

    /**
     * Formats a WGS84 [point] as an MGRS string at [precision] (default 1 m / 5 digits).
     */
    fun formatMgrs(
        point: GeoPoint,
        precision: Int = MgrsCoordinate.MAX_PRECISION,
        spaced: Boolean = true,
    ): String = toMgrs(point, precision).format(spaced = spaced)

    /**
     * Parses an MGRS string (case-insensitive, spaces optional) into a WGS84 [GeoPoint]
     * at the center of the encoded grid square.
     *
     * @throws IllegalArgumentException if [mgrs] is not a valid UTM-band MGRS coordinate.
     */
    fun fromMgrs(mgrs: String): GeoPoint =
        fromMgrsOrNull(mgrs) ?: throw IllegalArgumentException("Invalid MGRS coordinate: '$mgrs'")

    /**
     * Parses an MGRS string into a WGS84 [GeoPoint], returning `null` on invalid input.
     */
    @Suppress("ReturnCount")
    fun fromMgrsOrNull(mgrs: String): GeoPoint? {
        val cleaned = mgrs.uppercase(Locale.US).replace(WHITESPACE_REGEX, "")
        val match = MGRS_REGEX.matchEntire(cleaned) ?: return null

        val zone = match.groupValues[1].toIntOrNull() ?: return null
        if (zone !in MgrsCoordinate.MIN_ZONE..MgrsCoordinate.MAX_ZONE) return null

        val band = match.groupValues[2][0]
        val colLetter = match.groupValues[3][0]
        val rowLetter = match.groupValues[4][0]
        val digits = match.groupValues[5]

        if (digits.length % 2 != 0) return null
        val precision = digits.length / 2
        if (precision > MgrsCoordinate.MAX_PRECISION) return null

        val colIndex = COLUMN_LETTER_SETS[(zone - 1) % COLUMN_LETTER_SETS.size].indexOf(colLetter) + 1
        val rowLetterIdx = ROW_LETTERS.indexOf(rowLetter)
        if (colIndex <= 0 || rowLetterIdx < 0) return null

        val rowBase = if (zone % 2 == 0) EVEN_ZONE_ROW_OFFSET else 0
        val rowIndex = (rowLetterIdx - rowBase + ROW_LETTER_COUNT) % ROW_LETTER_COUNT
        val scale = 10.0.pow(MgrsCoordinate.MAX_PRECISION - precision)
        val halfCell = if (precision < MgrsCoordinate.MAX_PRECISION) scale / 2.0 else 0.5

        val eOffset = if (precision == 0) 0.0 else digits.substring(0, precision).toLong() * scale
        val nOffset = if (precision == 0) 0.0 else digits.substring(precision).toLong() * scale
        val easting = colIndex * SQUARE_SIZE_M.toDouble() + eOffset + halfCell
        val northingRemainder = rowIndex * SQUARE_SIZE_M.toDouble() + nOffset + halfCell

        val isNorthern = band >= 'N'
        val northing =
            UtmProjection.resolveNorthingForBand(
                zone = zone,
                band = band,
                easting = easting,
                northingRemainder = northingRemainder,
            ) ?: return null

        return UtmProjection.utmToLatLon(zone, isNorthern, easting, northing)
    }

    /**
     * Formats a WGS84 [point] as decimal degrees using a dot decimal separator, e.g. `50.45010, 30.52340`.
     */
    fun formatWgs84Decimal(
        point: GeoPoint,
        decimals: Int = DEFAULT_DECIMAL_PLACES,
    ): String {
        require(decimals in 0..8) { "Decimal places must be in [0, 8], got $decimals" }
        val pattern = "%.${decimals}f, %.${decimals}f"
        return String.format(Locale.US, pattern, point.latitude, point.longitude)
    }

    /**
     * Formats a WGS84 [point] in degrees/minutes/seconds, e.g. `50°27′00.4″N 30°31′24.2″E`.
     */
    fun formatWgs84Dms(point: GeoPoint): String =
        "${CoordFormat.formatDmsAxis(point.latitude, 'N', 'S')} ${CoordFormat.formatDmsAxis(point.longitude, 'E', 'W')}"

    /**
     * Parses a WGS84 coordinate string in decimal degrees (`50.4501, 30.5234`,
     * `50.4501 30.5234`, `50.4501° N, 30.5234° E`) or degrees/minutes/seconds
     * (`50°27′00.4″N 30°31′24.2″E`).
     *
     * Returns `null` when the input cannot be parsed or is outside WGS84 bounds.
     */
    @Suppress("ReturnCount")
    fun parseWgs84OrNull(input: String): GeoPoint? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        val parts =
            if (trimmed.contains(',') || trimmed.contains(';')) {
                trimmed.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
            } else {
                trimmed.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
            }
        if (parts.size != 2) return null

        val lat =
            CoordFormat.parseAxis(parts[0], HEMISPHERE_NUMBER_REGEX, 'N', 'S')
                ?: CoordFormat.parseDmsAxis(parts[0], 'N', 'S')
                ?: return null
        val lon =
            CoordFormat.parseAxis(parts[1], HEMISPHERE_NUMBER_REGEX, 'E', 'W')
                ?: CoordFormat.parseDmsAxis(parts[1], 'E', 'W')
                ?: return null
        return GeoPoint.ofOrNull(lat, lon)
    }
}

private object CoordFormat {
    private val DMS_AXIS_REGEX =
        Regex(
            "^([NSWE]?)\\s*(\\d{1,3})\\s*[°º]\\s*(\\d{1,2})\\s*['′’]\\s*(\\d{1,2}(?:\\.\\d+)?)\\s*[\"″”]\\s*([NSWE]?)$",
        )

    fun parseAxis(
        raw: String,
        regex: Regex,
        positive: Char,
        negative: Char,
    ): Double? {
        val match = regex.matchEntire(raw.uppercase(Locale.US).trim())
        val prefix = match?.groupValues?.get(1).orEmpty()
        val suffix = match?.groupValues?.get(3).orEmpty()
        val value = match?.groupValues?.get(2)?.toDoubleOrNull()
        val hemi = prefix.ifEmpty { suffix }
        val valid = match != null && !(prefix.isNotEmpty() && suffix.isNotEmpty()) && value != null && value.isFinite()
        return if (!valid) {
            null
        } else {
            when (hemi) {
                "" -> value
                positive.toString() -> abs(value)
                negative.toString() -> -abs(value)
                else -> null
            }
        }
    }

    @Suppress("ReturnCount")
    fun parseDmsAxis(
        raw: String,
        positive: Char,
        negative: Char,
    ): Double? {
        val match = DMS_AXIS_REGEX.matchEntire(raw.uppercase(Locale.US).trim()) ?: return null
        val prefix = match.groupValues[1]
        val suffix = match.groupValues[5]
        if (prefix.isNotEmpty() && suffix.isNotEmpty()) return null
        val hemi = prefix.ifEmpty { suffix }
        val degrees = match.groupValues[2].toDoubleOrNull() ?: return null
        val minutes = match.groupValues[3].toDoubleOrNull() ?: return null
        val seconds = match.groupValues[4].toDoubleOrNull() ?: return null
        if (minutes >= 60.0 || seconds >= 60.0) return null
        val magnitude = degrees + minutes / 60.0 + seconds / 3600.0
        return when (hemi) {
            "" -> magnitude
            positive.toString() -> magnitude
            negative.toString() -> -magnitude
            else -> null
        }
    }

    fun formatDmsAxis(
        value: Double,
        positive: Char,
        negative: Char,
    ): String {
        val hemi = if (value >= 0.0) positive else negative
        val totalTenths = (abs(value) * 36_000.0).roundToInt()
        val degrees = totalTenths / 36_000
        val remAfterDeg = totalTenths % 36_000
        val minutes = remAfterDeg / 600
        val seconds = (remAfterDeg % 600) / 10.0
        val secStr = String.format(Locale.US, "%04.1f", seconds)
        return String.format(
            Locale.US,
            "%d°%02d′%s″%c",
            degrees,
            minutes,
            secStr,
            hemi,
        )
    }
}

private object UtmProjection {
    private const val SEMI_MAJOR_AXIS = 6_378_137.0
    private const val INVERSE_FLATTENING = 298.257_223_563
    private const val FLATTENING = 1.0 / INVERSE_FLATTENING
    private const val E2 = FLATTENING * (2.0 - FLATTENING)
    private const val EP2 = E2 / (1.0 - E2)
    private const val E4 = E2 * E2
    private const val E6 = E4 * E2
    private const val UTM_SCALE_FACTOR = 0.9996
    private const val FALSE_EASTING = 500_000.0
    private const val FALSE_NORTHING_SOUTH = 10_000_000.0
    private const val ZONE_WIDTH_DEG = 6.0
    private const val HALF_GLOBE_DEG = 180.0
    private const val FULL_GLOBE_DEG = 360.0
    private const val CENTRAL_MERIDIAN_OFFSET = 3.0
    private const val BAND_HEIGHT_DEG = 8.0
    private const val BAND_X_SOUTH_DEG = 72.0
    private const val BAND_EDGE_TOLERANCE_DEG = 0.6
    private const val ROW_CYCLE_M = 2_000_000.0
    private const val MAX_ABS_FOOTPRINT_LATITUDE_DEG = 86.0

    // UTM/MGRS latitude coverage is [-80, 84]. Candidate row cycles outside the
    // encoded hemisphere's northing range lie beyond the poles, where Snyder's
    // inverse series diverges and can produce a bogus latitude inside the band.
    // The ranges include the 0.6 deg band-edge overhang and the 6 deg Svalbard
    // zone offset: northing(84.6 deg) is about 9,398,000 m and
    // northing(-80.6 deg) is about 1,050,000 m.
    private const val NORTHERN_MIN_NORTHING_M = 0.0
    private const val NORTHERN_MAX_NORTHING_M = 9_500_000.0
    private const val SOUTHERN_MIN_NORTHING_M = 900_000.0
    private const val SOUTHERN_MAX_NORTHING_M = FALSE_NORTHING_SOUTH
    private const val NORWAY_SOUTH_DEG = 56.0
    private const val NORWAY_NORTH_DEG = 64.0
    private const val NORWAY_WEST_DEG = 3.0
    private const val NORWAY_EAST_DEG = 12.0
    private const val SVALBARD_WEST_1 = 0.0
    private const val SVALBARD_EAST_1 = 9.0
    private const val SVALBARD_EAST_2 = 21.0
    private const val SVALBARD_EAST_3 = 33.0
    private const val SVALBARD_EAST_4 = 42.0

    data class UtmCoord(
        val easting: Double,
        val northing: Double,
    )

    fun computeUtmZone(
        latitude: Double,
        longitude: Double,
    ): Int {
        val lonNorm = normalizeLongitude(longitude)
        val standard = floor((lonNorm + HALF_GLOBE_DEG) / ZONE_WIDTH_DEG).toInt() + 1
        return when {
            latitude >= NORWAY_SOUTH_DEG && latitude < NORWAY_NORTH_DEG &&
                lonNorm >= NORWAY_WEST_DEG && lonNorm < NORWAY_EAST_DEG -> {
                32
            }

            latitude >= BAND_X_SOUTH_DEG && latitude < MgrsConverter.MAX_UTM_LATITUDE -> {
                svalbardZone(lonNorm, standard)
            }

            else -> {
                standard.coerceIn(MgrsCoordinate.MIN_ZONE, MgrsCoordinate.MAX_ZONE)
            }
        }
    }

    private fun svalbardZone(
        lonNorm: Double,
        standard: Int,
    ): Int =
        when {
            lonNorm >= SVALBARD_WEST_1 && lonNorm < SVALBARD_EAST_1 -> 31
            lonNorm >= SVALBARD_EAST_1 && lonNorm < SVALBARD_EAST_2 -> 33
            lonNorm >= SVALBARD_EAST_2 && lonNorm < SVALBARD_EAST_3 -> 35
            lonNorm >= SVALBARD_EAST_3 && lonNorm < SVALBARD_EAST_4 -> 37
            else -> standard
        }

    fun computeLatitudeBand(latitude: Double): Char {
        if (latitude >= BAND_X_SOUTH_DEG) return 'X'
        val index = floor((latitude - MgrsConverter.MIN_UTM_LATITUDE) / BAND_HEIGHT_DEG).toInt()
        return MgrsCoordinate.LATITUDE_BANDS[index.coerceIn(0, MgrsCoordinate.LATITUDE_BANDS.lastIndex)]
    }

    fun normalizeLongitude(longitude: Double): Double {
        if (!longitude.isFinite()) return longitude
        val wrapped = (longitude + HALF_GLOBE_DEG) % FULL_GLOBE_DEG
        return (if (wrapped < 0.0) wrapped + FULL_GLOBE_DEG else wrapped) - HALF_GLOBE_DEG
    }

    /**
     * Resolves which 2,000,000 m row cycle the encoded [northingRemainder] belongs to
     * by decoding every candidate cycle at the actual [easting] and choosing the one
     * whose latitude falls inside the encoded [band] (`C..X`).
     *
     * Northing at a fixed latitude varies across a zone (it decreases away from the
     * central meridian in the southern hemisphere), so comparing the remainder against
     * a single central-meridian northing is not reliable near band boundaries.
     *
     * A candidate may overhang the band edge by up to half an MGRS grid cell
     * ([BAND_EDGE_TOLERANCE_DEG]); returns `null` when no candidate lies that close
     * to the band instead of picking a cycle far outside it.
     */
    fun resolveNorthingForBand(
        zone: Int,
        band: Char,
        easting: Double,
        northingRemainder: Double,
    ): Double? {
        val bandIndex = MgrsCoordinate.LATITUDE_BANDS.indexOf(band)
        val bandMinLat = MgrsConverter.MIN_UTM_LATITUDE + bandIndex * BAND_HEIGHT_DEG
        val bandMaxLat = if (band == 'X') MgrsConverter.MAX_UTM_LATITUDE else bandMinLat + BAND_HEIGHT_DEG
        val isNorthern = band >= 'N'
        val minNorthing = if (isNorthern) NORTHERN_MIN_NORTHING_M else SOUTHERN_MIN_NORTHING_M
        val maxNorthing = if (isNorthern) NORTHERN_MAX_NORTHING_M else SOUTHERN_MAX_NORTHING_M
        val firstK = ceil((minNorthing - northingRemainder) / ROW_CYCLE_M).toInt()
        val lastK = floor((maxNorthing - northingRemainder) / ROW_CYCLE_M).toInt()
        val bandCenterLat = (bandMinLat + bandMaxLat) / 2.0
        var bestNorthing: Double? = null
        var bestScore = Double.MAX_VALUE
        for (k in firstK..lastK) {
            val candidateNorthing = northingRemainder + k * ROW_CYCLE_M
            val lat = utmToLatLon(zone, isNorthern, easting, candidateNorthing)?.latitude
            val score = if (lat == null) null else candidateScore(lat, bandMinLat, bandMaxLat, bandCenterLat)
            if (score != null && score < bestScore) {
                bestScore = score
                bestNorthing = candidateNorthing
            }
        }
        return bestNorthing
    }

    private fun candidateScore(
        latitude: Double,
        bandMinLat: Double,
        bandMaxLat: Double,
        bandCenterLat: Double,
    ): Double? {
        val outsideDeg =
            when {
                latitude < bandMinLat -> bandMinLat - latitude
                latitude > bandMaxLat -> latitude - bandMaxLat
                else -> 0.0
            }
        return if (outsideDeg <= BAND_EDGE_TOLERANCE_DEG) {
            // Prefer a candidate inside the band; break any tie by band-center distance.
            outsideDeg + abs(latitude - bandCenterLat) * 1e-6
        } else {
            null
        }
    }

    fun centralMeridian(zone: Int): Double = (zone - 1) * ZONE_WIDTH_DEG - HALF_GLOBE_DEG + CENTRAL_MERIDIAN_OFFSET

    fun latLonToUtm(
        latitude: Double,
        longitude: Double,
        zone: Int,
    ): UtmCoord {
        val phi = Math.toRadians(latitude)
        val lambda = Math.toRadians(longitude)
        val lambda0 = Math.toRadians(centralMeridian(zone))
        val sinPhi = sin(phi)
        val cosPhi = cos(phi)
        val tanPhi = tan(phi)

        val n = SEMI_MAJOR_AXIS / sqrt(1.0 - E2 * sinPhi * sinPhi)
        val t = tanPhi * tanPhi
        val c = EP2 * cosPhi * cosPhi
        val aCoef = cosPhi * (lambda - lambda0)
        val m = meridionalArc(phi)
        val a2 = aCoef * aCoef
        val a3 = a2 * aCoef
        val a4 = a3 * aCoef
        val a5 = a4 * aCoef
        val a6 = a5 * aCoef

        val easting =
            UTM_SCALE_FACTOR * n * (
                aCoef +
                    (1.0 - t + c) * a3 / 6.0 +
                    (5.0 - 18.0 * t + t * t + 72.0 * c - 58.0 * EP2) * a5 / 120.0
            ) + FALSE_EASTING
        var northing =
            UTM_SCALE_FACTOR * (
                m +
                    n * tanPhi * (
                        a2 / 2.0 +
                            (5.0 - t + 9.0 * c + 4.0 * c * c) * a4 / 24.0 +
                            (61.0 - 58.0 * t + t * t + 600.0 * c - 330.0 * EP2) * a6 / 720.0
                    )
            )
        if (latitude < 0.0) northing += FALSE_NORTHING_SOUTH
        return UtmCoord(easting = easting, northing = northing)
    }

    fun utmToLatLon(
        zone: Int,
        isNorthern: Boolean,
        easting: Double,
        northing: Double,
    ): GeoPoint? {
        val x = easting - FALSE_EASTING
        val y = if (isNorthern) northing else northing - FALSE_NORTHING_SOUTH
        val m = y / UTM_SCALE_FACTOR
        val mu = m / (SEMI_MAJOR_AXIS * (1.0 - E2 / 4.0 - 3.0 * E4 / 64.0 - 5.0 * E6 / 256.0))
        val e1 = (1.0 - sqrt(1.0 - E2)) / (1.0 + sqrt(1.0 - E2))
        val e1Sq = e1 * e1
        val e1Cube = e1Sq * e1
        val e1Quad = e1Sq * e1Sq
        val phi1 =
            mu +
                (3.0 * e1 / 2.0 - 27.0 * e1Cube / 32.0) * sin(2.0 * mu) +
                (21.0 * e1Sq / 16.0 - 55.0 * e1Quad / 32.0) * sin(4.0 * mu) +
                (151.0 * e1Cube / 96.0) * sin(6.0 * mu) +
                (1097.0 * e1Quad / 512.0) * sin(8.0 * mu)

        if (!phi1.isFinite() || abs(Math.toDegrees(phi1)) > MAX_ABS_FOOTPRINT_LATITUDE_DEG) {
            return null
        }
        val sinPhi1 = sin(phi1)
        val cosPhi1 = cos(phi1)
        val tanPhi1 = tan(phi1)
        val n1 = SEMI_MAJOR_AXIS / sqrt(1.0 - E2 * sinPhi1 * sinPhi1)
        val t1 = tanPhi1 * tanPhi1
        val c1 = EP2 * cosPhi1 * cosPhi1
        val denom = 1.0 - E2 * sinPhi1 * sinPhi1
        val r1 = SEMI_MAJOR_AXIS * (1.0 - E2) / (denom * sqrt(denom))
        val d = x / (n1 * UTM_SCALE_FACTOR)
        val d2 = d * d
        val d3 = d2 * d
        val d4 = d3 * d
        val d5 = d4 * d
        val d6 = d5 * d
        val lonOriginRad = Math.toRadians(centralMeridian(zone))
        val latRad =
            phi1 -
                (n1 * tanPhi1 / r1) * (
                    d2 / 2.0 -
                        (5.0 + 3.0 * t1 + 10.0 * c1 - 4.0 * c1 * c1 - 9.0 * EP2) * d4 / 24.0 +
                        (61.0 + 90.0 * t1 + 298.0 * c1 + 45.0 * t1 * t1 - 252.0 * EP2 - 3.0 * c1 * c1) * d6 / 720.0
                )
        val lonTerm =
            d -
                (1.0 + 2.0 * t1 + c1) * d3 / 6.0 +
                (5.0 - 2.0 * c1 + 28.0 * t1 - 3.0 * c1 * c1 + 8.0 * EP2 + 24.0 * t1 * t1) * d5 / 120.0
        val lonRad = lonOriginRad + lonTerm / cosPhi1
        // A cell centre touching the +/-180 antimeridian can project slightly past
        // the meridian; wrap it into [-180, 180) so zone 1/60 edge cells decode.
        val lonDeg = normalizeLongitude(Math.toDegrees(lonRad))
        return GeoPoint.ofOrNull(Math.toDegrees(latRad), lonDeg)
    }

    private fun meridionalArc(phi: Double): Double =
        SEMI_MAJOR_AXIS * (
            (1.0 - E2 / 4.0 - 3.0 * E4 / 64.0 - 5.0 * E6 / 256.0) * phi -
                (3.0 * E2 / 8.0 + 3.0 * E4 / 32.0 + 45.0 * E6 / 1024.0) * sin(2.0 * phi) +
                (15.0 * E4 / 256.0 + 45.0 * E6 / 1024.0) * sin(4.0 * phi) -
                (35.0 * E6 / 3072.0) * sin(6.0 * phi)
        )
}
