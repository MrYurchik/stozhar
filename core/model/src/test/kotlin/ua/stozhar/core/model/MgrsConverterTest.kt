package ua.stozhar.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot

class MgrsConverterTest {
    @Test
    fun matchesReferenceMgrsVectors() {
        // Reference vectors generated independently with the GEOTRANS-based
        // Python `mgrs` library at 1 m (precision 5).
        val references =
            listOf(
                GeoPoint(50.4501, 30.5234) to "36UUA2418291607", // Kyiv
                GeoPoint(49.8397, 24.0297) to "35UKR8643625040", // Lviv
                GeoPoint(46.4825, 30.7233) to "36TUS2525050177", // Odesa
                GeoPoint(49.9935, 36.2304) to "37UCR0149741584", // Kharkiv
                GeoPoint(48.4647, 35.0462) to "36UXU5125769973", // Dnipro
                GeoPoint(47.8388, 35.1396) to "36TXU6009700600", // Zaporizhzhia
                GeoPoint(46.6354, 32.6169) to "36TVS7067764720", // Kherson
                GeoPoint(48.6208, 22.2879) to "34UEU9491286103", // Uzhhorod
                GeoPoint(44.9521, 34.1024) to "36TWQ8695878220", // Simferopol
                GeoPoint(0.0, 0.0) to "31NAA6602100000", // Equator / Prime Meridian
                GeoPoint(-33.8688, 151.2093) to "56HLH3436850948", // Sydney
                GeoPoint(38.8977, -77.0365) to "18SUJ2339407395", // Washington DC
                GeoPoint(51.5074, -0.1278) to "30UXC9931610163", // London
                GeoPoint(-54.8019, -68.3030) to "19FEV4480527029", // Ushuaia
            )

        references.forEach { (point, expected) ->
            val actual = MgrsConverter.formatMgrs(point, precision = 5, spaced = false)
            assertEquals("MGRS mismatch for $point", expected, actual)
            val spaced = MgrsConverter.formatMgrs(point, precision = 5, spaced = true)
            assertEquals(spacedReference(expected), spaced)
        }
    }

    private fun spacedReference(code: String): String =
        listOf(
            code.substring(0, 3),
            code.substring(3, 5),
            code.substring(5, 10),
            code.substring(10),
        ).joinToString(" ")

    @Test
    fun ukraineReferencePointsRoundTripWithinOneMeter() {
        val referencePoints =
            listOf(
                GeoPoint(50.4501, 30.5234), // Kyiv (Maidan Nezalezhnosti)
                GeoPoint(49.8397, 24.0297), // Lviv (Rynok Square)
                GeoPoint(46.4825, 30.7233), // Odesa (center)
                GeoPoint(49.9935, 36.2304), // Kharkiv (Freedom Square)
                GeoPoint(48.4647, 35.0462), // Dnipro
                GeoPoint(47.8388, 35.1396), // Zaporizhzhia
                GeoPoint(46.6354, 32.6169), // Kherson
                GeoPoint(48.6208, 22.2879), // Uzhhorod
                GeoPoint(44.9521, 34.1024), // Simferopol
            )

        referencePoints.forEach { point ->
            val mgrs = MgrsConverter.formatMgrs(point, precision = 5)
            val roundTripped = MgrsConverter.fromMgrs(mgrs)
            // 1 m grid precision corresponds to <= 0.000015 deg in latitude/longitude.
            assertEquals("Lat mismatch for $point -> $mgrs", point.latitude, roundTripped.latitude, 0.00002)
            assertEquals("Lon mismatch for $point -> $mgrs", point.longitude, roundTripped.longitude, 0.00002)
            assertEquals("Re-encode mismatch for $point", mgrs, MgrsConverter.formatMgrs(roundTripped, precision = 5))
        }
    }

    @Test
    fun knownMgrsZonesAndBandsForUkraine() {
        // Kyiv lies in zone 36U, square UA
        val kyiv = MgrsConverter.toMgrs(GeoPoint(50.4501, 30.5234))
        assertEquals(36, kyiv.zone)
        assertEquals('U', kyiv.latitudeBand)
        assertEquals("UA", kyiv.gridSquare)

        // Lviv (24.0297 E) lies just east of the 24 E boundary: zone 35U, square KR
        val lviv = MgrsConverter.toMgrs(GeoPoint(49.8397, 24.0297))
        assertEquals(35, lviv.zone)
        assertEquals('U', lviv.latitudeBand)
        assertEquals("KR", lviv.gridSquare)

        // Uzhhorod lies in zone 34U
        val uzhhorod = MgrsConverter.toMgrs(GeoPoint(48.6208, 22.2879))
        assertEquals(34, uzhhorod.zone)
        assertEquals('U', uzhhorod.latitudeBand)

        // Kharkiv lies in zone 37U
        val kharkiv = MgrsConverter.toMgrs(GeoPoint(49.9935, 36.2304))
        assertEquals(37, kharkiv.zone)
        assertEquals('U', kharkiv.latitudeBand)

        // Odesa lies in zone 36T
        val odesa = MgrsConverter.toMgrs(GeoPoint(46.4825, 30.7233))
        assertEquals(36, odesa.zone)
        assertEquals('T', odesa.latitudeBand)
    }

    @Test
    fun precisionTruncationAndFormatting() {
        val kyiv = GeoPoint(50.4501, 30.5234)
        val p5 = MgrsConverter.formatMgrs(kyiv, precision = 5)
        val p4 = MgrsConverter.formatMgrs(kyiv, precision = 4)
        val p3 = MgrsConverter.formatMgrs(kyiv, precision = 3)
        val p2 = MgrsConverter.formatMgrs(kyiv, precision = 2)
        val p1 = MgrsConverter.formatMgrs(kyiv, precision = 1)
        val p0 = MgrsConverter.formatMgrs(kyiv, precision = 0)

        val parts5 = p5.split(" ")
        val parts4 = p4.split(" ")
        val parts3 = p3.split(" ")
        val parts2 = p2.split(" ")
        val parts1 = p1.split(" ")

        assertEquals(4, parts5.size)
        assertEquals(5, parts5[2].length)
        assertEquals(5, parts5[3].length)
        assertEquals(parts5[2].take(4), parts4[2])
        assertEquals(parts5[3].take(4), parts4[3])
        assertEquals(parts5[2].take(3), parts3[2])
        assertEquals(parts5[3].take(3), parts3[3])
        assertEquals(parts5[2].take(2), parts2[2])
        assertEquals(parts5[3].take(2), parts2[3])
        assertEquals(parts5[2].take(1), parts1[2])
        assertEquals(parts5[3].take(1), parts1[3])
        assertEquals("36U UA", p0)
    }

    @Test
    fun compactAndLowercaseMgrsStringsParseCorrectly() {
        val point = GeoPoint(50.4501, 30.5234)
        val spaced = MgrsConverter.formatMgrs(point, spaced = true)
        val compact = MgrsConverter.formatMgrs(point, spaced = false)
        val lowercase = spaced.lowercase()

        val fromCompact = MgrsConverter.fromMgrs(compact)
        val fromLower = MgrsConverter.fromMgrs(lowercase)
        assertEquals(point.latitude, fromCompact.latitude, 0.00002)
        assertEquals(point.longitude, fromCompact.longitude, 0.00002)
        assertEquals(fromCompact.latitude, fromLower.latitude, 1e-9)
        assertEquals(fromCompact.longitude, fromLower.longitude, 1e-9)
    }

    @Test
    fun norwayAndSvalbardSpecialZones() {
        // Bergen, Norway: 60.3913 N, 5.3221 E -> zone 32V (not 31V)
        assertEquals(32, MgrsConverter.computeUtmZone(60.3913, 5.3221))
        // Svalbard: 78.2232 N, 15.6267 E -> zone 33X
        assertEquals(33, MgrsConverter.computeUtmZone(78.2232, 15.6267))
        // Zone 31X edge
        assertEquals(31, MgrsConverter.computeUtmZone(75.0, 4.0))
        // Zone 35X edge
        assertEquals(35, MgrsConverter.computeUtmZone(75.0, 25.0))
        // Zone 37X edge
        assertEquals(37, MgrsConverter.computeUtmZone(75.0, 38.0))
    }

    @Test
    fun southernHemisphereAndEquatorRoundTrip() {
        val globals =
            listOf(
                GeoPoint(0.0, 0.0), // Equator & Prime Meridian (31N)
                GeoPoint(-33.8688, 151.2093), // Sydney (56H)
                GeoPoint(38.8977, -77.0365), // Washington DC (18S)
                GeoPoint(51.5074, -0.1278), // London (30U)
                GeoPoint(-54.8019, -68.3030), // Ushuaia (19F)
            )
        globals.forEach { point ->
            val mgrs = MgrsConverter.formatMgrs(point, precision = 5)
            val back = MgrsConverter.fromMgrs(mgrs)
            assertEquals("Lat $point -> $mgrs", point.latitude, back.latitude, 0.00002)
            assertEquals("Lon $point -> $mgrs", point.longitude, back.longitude, 0.00002)
        }
        assertEquals("31N", MgrsConverter.toMgrs(GeoPoint(0.0, 0.0)).let { "${it.zone}${it.latitudeBand}" })
        assertEquals("56H", MgrsConverter.toMgrs(GeoPoint(-33.8688, 151.2093)).let { "${it.zone}${it.latitudeBand}" })
        assertEquals("18S", MgrsConverter.toMgrs(GeoPoint(38.8977, -77.0365)).let { "${it.zone}${it.latitudeBand}" })
        assertEquals("30U", MgrsConverter.toMgrs(GeoPoint(51.5074, -0.1278)).let { "${it.zone}${it.latitudeBand}" })
    }

    @Test
    fun polarLatitudesAreRejected() {
        assertNull(MgrsConverter.toMgrsOrNull(GeoPoint(84.0, 0.0)))
        assertNull(MgrsConverter.toMgrsOrNull(GeoPoint(-80.1, 0.0)))
        assertNotNull(MgrsConverter.toMgrsOrNull(GeoPoint(83.9, 0.0)))
        assertNotNull(MgrsConverter.toMgrsOrNull(GeoPoint(-80.0, 0.0)))
    }

    @Test
    fun invalidMgrsStringsReturnNull() {
        assertNull(MgrsConverter.fromMgrsOrNull(""))
        assertNull(MgrsConverter.fromMgrsOrNull("61U UA 12345 12345"))
        assertNull(MgrsConverter.fromMgrsOrNull("0U UA 12345 12345"))
        assertNull(MgrsConverter.fromMgrsOrNull("36I UA 12345 12345"))
        assertNull(MgrsConverter.fromMgrsOrNull("36U UA 1234 567")) // odd digits
        assertNull(MgrsConverter.fromMgrsOrNull("36U AA 12345 12345"))
        assertNull(MgrsConverter.fromMgrsOrNull("36U UA 123456 123456"))
    }

    @Test
    fun decodesSouthernHemisphereBandBoundaryReferences() {
        // GEOTRANS reference strings near southern band boundaries, far from
        // the central meridian. Regression for the 2,000,000 m row-cycle bug.
        val references =
            listOf(
                "10CES5043618403" to GeoPoint(-79.9900, -120.4000), // band C
                "10DEF8969810247" to GeoPoint(-71.9900, -120.4000), // band D
                "25DEA9659309937" to GeoPoint(-71.9900, -30.2000), // band D, zone 25
                "36DVF1719810533" to GeoPoint(-71.9900, 30.6000), // band D, zone 36
                "10EFQ2719001505" to GeoPoint(-63.9900, -120.4000), // band E
            )
        references.forEach { (mgrs, expected) ->
            val decoded = MgrsConverter.fromMgrsOrNull(mgrs)
            assertNotNull("Failed to decode $mgrs", decoded)
            assertEquals("Lat mismatch for $mgrs", expected.latitude, decoded!!.latitude, 0.0005)
            assertEquals("Lon mismatch for $mgrs", expected.longitude, decoded.longitude, 0.0005)
            val reencoded = MgrsConverter.formatMgrs(decoded, precision = 5, spaced = false)
            assertEquals("Re-encode mismatch for $mgrs", mgrs, reencoded)
        }
    }

    @Test
    fun decodesAntimeridianZoneEdgeReferences() {
        // GEOTRANS (Python `mgrs` 1.7.1) toLatLon references for valid MGRS
        // cells touching the zone 1 / zone 60 +/-180 antimeridian edge.
        // Regression for the wrapped cell-centre longitude rejecting the
        // correct 2,000,000 m row-cycle candidate.
        val references =
            listOf(
                Triple("1CDM418170", -79.998784, 179.999443),
                Triple("1CDM4117", -79.994596, 179.982619),
                Triple("1DCJ533984", -64.009724, 179.999882),
                Triple("1DCA90", -72.030553, 179.949509),
                Triple("60DXF00", -72.030553, -179.949509),
                Triple("1NAA60", 0.045174, 179.990832),
            )
        references.forEach { (mgrs, expectedLat, expectedLon) ->
            val decoded = MgrsConverter.fromMgrsOrNull(mgrs)
            assertNotNull("Failed to decode $mgrs", decoded)
            assertTrue(
                "Longitude out of WGS84 range for $mgrs: ${decoded!!.longitude}",
                decoded.longitude in -180.0..180.0,
            )
            val errorMetres = distanceMetres(decoded.latitude, decoded.longitude, expectedLat, expectedLon)
            assertTrue(
                "Decode mismatch for $mgrs: got (${decoded.latitude}, ${decoded.longitude}), " +
                    "expected ($expectedLat, $expectedLon), error ${formatMetres(errorMetres)} m",
                errorMetres <= 3.0,
            )
        }
    }

    @Test
    fun decodesAntimeridianSweepWithinThreeMetresOfGeotrans() {
        // 852 unique GEOTRANS decode vectors: zones 1 and 60 at longitudes
        // +/-179.5 ... +/-179.9999 across bands C-X and precisions 1-5.
        val vectors = loadAntimeridianVectors()
        assertTrue("Expected a broad antimeridian sweep, got ${vectors.size}", vectors.size >= 800)
        assertAntimeridianCoverage(vectors)
        vectors.forEach { (mgrs, expectedLat, expectedLon) ->
            val decoded = MgrsConverter.fromMgrsOrNull(mgrs)
            assertNotNull("Failed to decode $mgrs", decoded)
            assertTrue(
                "Longitude out of WGS84 range for $mgrs: ${decoded!!.longitude}",
                decoded.longitude in -180.0..180.0,
            )
            assertTrue(
                "Decoded latitude outside encoded band for $mgrs: ${decoded.latitude}",
                latitudeInsideEncodedBand(mgrs, decoded.latitude),
            )
            val errorMetres = distanceMetres(decoded.latitude, decoded.longitude, expectedLat, expectedLon)
            assertTrue(
                "Decode mismatch for $mgrs: got (${decoded.latitude}, ${decoded.longitude}), " +
                    "expected ($expectedLat, $expectedLon), error ${formatMetres(errorMetres)} m",
                errorMetres <= 3.0,
            )
        }
    }

    @Test
    fun rejectsMgrsStringWithNoRowCycleInsideEncodedBand() {
        // Band J spans -32..-24 degrees but at this easting and row letter every
        // 2,000,000 m cycle candidate lies more than 5 degrees outside it
        // (nearest about -37.0 degrees). Reject instead of returning that point.
        assertNull(MgrsConverter.fromMgrsOrNull("36JWE00"))
    }

    @Test
    fun decodesLatitudeBandEdgeReferences() {
        // GEOTRANS (Python `mgrs` 1.7.1) toLatLon references for cells whose
        // centres overhang a latitude-band edge. Regression for the diverged
        // near-pole row cycle that used to beat the true cycle.
        val references =
            listOf(
                Triple("32CNF31", -71.962107, 10.012757),
                Triple("32CNF3410", -72.002519, 10.000454),
                Triple("32CNF344106", -72.001182, 9.998932),
                Triple("32CNF34481066", -72.001043, 9.999939),
                Triple("32CNF3448710669", -72.001002, 10.000010),
                Triple("37XDV68", 71.962107, 37.987243),
                Triple("37XDV6589", 72.002519, 37.999546),
                Triple("37XDV655892", 72.000286, 38.001116),
                Triple("37XDV65518921", 71.999967, 38.000118),
                Triple("37XDV6551089218", 71.999998, 37.999986),
                Triple("39XVV68", 71.962107, 49.987243),
                Triple("39XVV6589", 72.002519, 49.999546),
                Triple("39XVV655892", 72.000286, 50.001116),
                Triple("39XVV65518921", 71.999967, 50.000118),
                Triple("39XVV6551089218", 71.999998, 49.999986),
                Triple("32WNE34", 71.603543, 9.993691),
                Triple("32WNE3489", 72.002519, 10.000454),
                Triple("32WNE344891", 71.999389, 9.998836),
                Triple("32WNE34498910", 71.998979, 10.000119),
                Triple("32WNE3449089107", 71.999003, 9.999989),
                Triple("37XDV6551189229", 72.000096, 38.000010),
                Triple("39XVV6551189229", 72.000096, 50.000010),
                Triple("32DNF3410", -72.002519, 10.000454),
                Triple("32CNF3448810770", -72.000096, 9.999990),
                Triple("32CNF344107", -72.000286, 9.998884),
                Triple("39XVV65518922", 72.000057, 50.000113),
            )
        references.forEach { (mgrs, expectedLat, expectedLon) ->
            val decoded = MgrsConverter.fromMgrsOrNull(mgrs)
            assertNotNull("Failed to decode $mgrs", decoded)
            assertTrue(
                "Longitude out of WGS84 range for $mgrs: ${decoded!!.longitude}",
                decoded.longitude in -180.0..180.0,
            )
            assertTrue(
                "Decoded latitude outside encoded band for $mgrs: ${decoded.latitude}",
                latitudeInsideEncodedBand(mgrs, decoded.latitude),
            )
            val errorMetres = distanceMetres(decoded.latitude, decoded.longitude, expectedLat, expectedLon)
            assertTrue(
                "Decode mismatch for $mgrs: got (${decoded.latitude}, ${decoded.longitude}), " +
                    "expected ($expectedLat, $expectedLon), error ${formatMetres(errorMetres)} m",
                errorMetres <= 3.0,
            )
        }
    }

    @Test
    fun decodesBandEdgeSweepWithinThreeMetresOfGeotrans() {
        // GEOTRANS (mgrs 1.7.1) encode -> decode vectors near northern and
        // southern latitude-band boundaries across zones, columns and
        // precisions 1-5.
        val vectors = loadBandEdgeVectors()
        assertTrue("Expected a broad band-edge sweep, got ${vectors.size}", vectors.size >= 5000)
        assertBandEdgeCoverage(vectors)
        vectors.forEach { vector ->
            val source = GeoPoint(vector.sourceLat, vector.sourceLon)
            val encoded = MgrsConverter.formatMgrs(source, precision = vector.precision, spaced = false)
            assertEquals(
                "Encode mismatch for $source at precision ${vector.precision}",
                vector.mgrs,
                encoded,
            )
            val decoded = MgrsConverter.fromMgrsOrNull(encoded)
            assertNotNull("Failed to decode ${vector.mgrs}", decoded)
            assertTrue(
                "Longitude out of WGS84 range for ${vector.mgrs}: ${decoded!!.longitude}",
                decoded.longitude in -180.0..180.0,
            )
            assertTrue(
                "Decoded latitude outside encoded band for ${vector.mgrs}: ${decoded.latitude}",
                latitudeInsideEncodedBand(vector.mgrs, decoded.latitude),
            )
            val errorMetres =
                distanceMetres(
                    decoded.latitude,
                    decoded.longitude,
                    vector.expectedLat,
                    vector.expectedLon,
                )
            assertTrue(
                "Decode mismatch for ${vector.mgrs}: got (${decoded.latitude}, ${decoded.longitude}), " +
                    "expected (${vector.expectedLat}, ${vector.expectedLon}), error ${formatMetres(errorMetres)} m",
                errorMetres <= 3.0,
            )
        }
    }

    private data class BandEdgeVector(
        val sourceLat: Double,
        val sourceLon: Double,
        val precision: Int,
        val mgrs: String,
        val expectedLat: Double,
        val expectedLon: Double,
    )

    private fun loadBandEdgeVectors(): List<BandEdgeVector> {
        val stream = MgrsConverterTest::class.java.getResourceAsStream(BAND_EDGE_VECTORS_RESOURCE)
        assertNotNull("Missing test resource $BAND_EDGE_VECTORS_RESOURCE", stream)
        return stream!!.bufferedReader().useLines { lines ->
            lines
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .map { parseBandEdgeVector(it) }
                .toList()
        }
    }

    private fun parseBandEdgeVector(line: String): BandEdgeVector {
        val parts = line.split(',')
        assertEquals("Malformed vector row: $line", 6, parts.size)
        return BandEdgeVector(
            sourceLat = parts[0].toDouble(),
            sourceLon = parts[1].toDouble(),
            precision = parts[2].toInt(),
            mgrs = parts[3],
            expectedLat = parts[4].toDouble(),
            expectedLon = parts[5].toDouble(),
        )
    }

    private fun assertBandEdgeCoverage(vectors: List<BandEdgeVector>) {
        val zones = mutableSetOf<Int>()
        val bands = mutableSetOf<Char>()
        val precisions = mutableSetOf<Int>()
        vectors.forEach { vector ->
            val match = MGRS_VECTOR_REGEX.matchEntire(vector.mgrs)
            assertNotNull("Malformed MGRS vector ${vector.mgrs}", match)
            zones += match!!.groupValues[1].toInt()
            bands += match.groupValues[2][0]
            precisions += vector.precision
        }
        assertEquals(
            "Expected zones 1, 10, 31, 32, 33, 37, 39 and 56",
            setOf(1, 10, 31, 32, 33, 37, 39, 56),
            zones,
        )
        assertTrue(
            "Expected northern and southern band coverage, got $bands",
            bands.any { it >= 'N' } && bands.any { it < 'N' && it in MgrsCoordinate.LATITUDE_BANDS },
        )
        assertEquals("Expected precisions 1-5", setOf(1, 2, 3, 4, 5), precisions)
    }

    private fun loadAntimeridianVectors(): List<Triple<String, Double, Double>> {
        val stream = MgrsConverterTest::class.java.getResourceAsStream(ANTIMERIDIAN_VECTORS_RESOURCE)
        assertNotNull("Missing test resource $ANTIMERIDIAN_VECTORS_RESOURCE", stream)
        return stream!!.bufferedReader().useLines { lines ->
            lines
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .map { parseAntimeridianVector(it) }
                .toList()
        }
    }

    private fun parseAntimeridianVector(line: String): Triple<String, Double, Double> {
        val parts = line.split(',')
        assertEquals("Malformed vector row: $line", 3, parts.size)
        return Triple(parts[0], parts[1].toDouble(), parts[2].toDouble())
    }

    private fun assertAntimeridianCoverage(vectors: List<Triple<String, Double, Double>>) {
        val zones = mutableSetOf<Int>()
        val bands = mutableSetOf<Char>()
        val precisions = mutableSetOf<Int>()
        vectors.forEach { (mgrs, _, _) ->
            val match = MGRS_VECTOR_REGEX.matchEntire(mgrs)
            assertNotNull("Malformed MGRS vector $mgrs", match)
            zones += match!!.groupValues[1].toInt()
            bands += match.groupValues[2][0]
            precisions += match.groupValues[5].length / 2
        }
        assertEquals("Expected zones 1 and 60", setOf(1, 60), zones)
        assertEquals("Expected all UTM bands C-X", MgrsCoordinate.LATITUDE_BANDS.toSet(), bands)
        assertEquals("Expected precisions 1-5", setOf(1, 2, 3, 4, 5), precisions)
    }

    private fun latitudeInsideEncodedBand(
        mgrs: String,
        latitude: Double,
    ): Boolean {
        val match = MGRS_VECTOR_REGEX.matchEntire(mgrs) ?: return false
        val band = match.groupValues[2][0]
        val bandIndex = MgrsCoordinate.LATITUDE_BANDS.indexOf(band)
        val bandMin = MgrsConverter.MIN_UTM_LATITUDE + bandIndex * BAND_HEIGHT_DEG
        val bandMax = if (band == 'X') MgrsConverter.MAX_UTM_LATITUDE else bandMin + BAND_HEIGHT_DEG
        return latitude >= bandMin - 0.1 && latitude <= bandMax + 0.1
    }

    private fun distanceMetres(
        actualLat: Double,
        actualLon: Double,
        expectedLat: Double,
        expectedLon: Double,
    ): Double {
        val meanLatRad = Math.toRadians((actualLat + expectedLat) / 2.0)
        val north = (actualLat - expectedLat) * METRES_PER_DEGREE
        val east = longitudeDelta(actualLon, expectedLon) * METRES_PER_DEGREE * cos(meanLatRad)
        return hypot(north, east)
    }

    private fun longitudeDelta(
        actual: Double,
        expected: Double,
    ): Double {
        var delta = actual - expected
        while (delta > HALF_TURN_DEG) delta -= FULL_TURN_DEG
        while (delta < -HALF_TURN_DEG) delta += FULL_TURN_DEG
        return delta
    }

    private fun formatMetres(value: Double): String = String.format(Locale.US, "%.2f", value)

    @Test
    fun roundTripsBandBoundariesAcrossAllBandsAndHemispheres() {
        val points = boundaryZonePoints(MgrsCoordinate.LATITUDE_BANDS.toList(), BOUNDARY_LON_OFFSETS_3)
        assertTrue("Expected a large boundary sweep, got ${points.size}", points.size > 500)
        points.forEach { (zone, point) -> assertBandBoundaryRoundTrip(zone, point) }
    }

    @Test
    fun roundTripsNorthernBandBoundariesAsControl() {
        val northernBands = MgrsCoordinate.LATITUDE_BANDS.filter { it >= 'N' }.toList()
        val points = boundaryZonePoints(northernBands, BOUNDARY_LON_OFFSETS_2)
        assertTrue("Expected a northern boundary sweep, got ${points.size}", points.size > 200)
        points.forEach { (zone, point) -> assertBandBoundaryRoundTrip(zone, point) }
    }

    private fun assertBandBoundaryRoundTrip(
        zone: Int,
        point: GeoPoint,
    ) {
        val band = MgrsConverter.toMgrs(point).latitudeBand
        val bandIndex = MgrsCoordinate.LATITUDE_BANDS.indexOf(band)
        val bandMin = MgrsConverter.MIN_UTM_LATITUDE + bandIndex * 8.0
        val bandMax = if (band == 'X') MgrsConverter.MAX_UTM_LATITUDE else bandMin + 8.0
        val mgrs = MgrsConverter.formatMgrs(point, precision = 5)
        val back = MgrsConverter.fromMgrs(mgrs)
        assertEquals("Lat $zone/$point -> $mgrs", point.latitude, back.latitude, 0.00005)
        assertEquals("Lon $zone/$point -> $mgrs", point.longitude, back.longitude, 0.00005)
        assertEquals("Band $zone/$point -> $mgrs", band, MgrsConverter.toMgrs(back).latitudeBand)
        assertTrue(
            "Decoded lat outside band $band: $mgrs -> ${back.latitude}",
            back.latitude >= bandMin - 0.05 && back.latitude < bandMax + 0.05,
        )
    }

    private fun boundaryZonePoints(
        bands: List<Char>,
        lonOffsets: List<Double>,
    ): List<Pair<Int, GeoPoint>> {
        val lats =
            bands.flatMap { band ->
                val bandMin =
                    MgrsConverter.MIN_UTM_LATITUDE +
                        MgrsCoordinate.LATITUDE_BANDS.indexOf(band) * 8.0
                BOUNDARY_LAT_OFFSETS.map { bandMin + it }
            }
        val zones = listOf(1, 10, 18, 25, 31, 36, 56)
        val zoneLons =
            zones.flatMap { zone ->
                val cm = (zone - 1) * 6.0 - 180.0 + 3.0
                lonOffsets.map { zone to cm + it }
            }
        return lats.flatMap { lat ->
            zoneLons.mapNotNull { (zone, lon) ->
                // Skip longitudes outside the zone's latitude-dependent
                // special zones (Norway 32V, Svalbard X bands).
                if (MgrsConverter.computeUtmZone(lat, lon) == zone) {
                    zone to GeoPoint(lat, lon)
                } else {
                    null
                }
            }
        }
    }

    private companion object {
        const val ANTIMERIDIAN_VECTORS_RESOURCE = "/mgrs_antimeridian_vectors.csv"
        const val BAND_EDGE_VECTORS_RESOURCE = "/mgrs_band_edge_vectors.csv"
        const val BAND_HEIGHT_DEG = 8.0
        const val METRES_PER_DEGREE = 111_320.0
        const val HALF_TURN_DEG = 180.0
        const val FULL_TURN_DEG = 360.0
        val MGRS_VECTOR_REGEX = Regex("^(\\d{1,2})([C-HJ-NP-X])([A-HJ-NP-Z])([A-HJ-NP-V])(\\d+)$")
        val BOUNDARY_LAT_OFFSETS: List<Double> = listOf(0.001, 0.01, 0.05)
        val BOUNDARY_LON_OFFSETS_3: List<Double> = listOf(-2.9, 0.0, 2.9)
        val BOUNDARY_LON_OFFSETS_2: List<Double> = listOf(-2.9, 2.9)
    }

    @Test
    fun parseAndFormatWgs84DecimalAndDms() {
        val kyiv = GeoPoint(50.4501, 30.5234)
        assertEquals("50.45010, 30.52340", MgrsConverter.formatWgs84Decimal(kyiv))
        val dms = MgrsConverter.formatWgs84Dms(kyiv)
        assertEquals("50°27′00.4″N 30°31′24.2″E", dms)
        val parsedDms = MgrsConverter.parseWgs84OrNull(dms)
        assertNotNull("Failed to parse own DMS output '$dms'", parsedDms)
        assertEquals(kyiv.latitude, parsedDms!!.latitude, 1e-4)
        assertEquals(kyiv.longitude, parsedDms.longitude, 1e-4)

        val sydneyDms = MgrsConverter.formatWgs84Dms(GeoPoint(-33.8688, 151.2093))
        val parsedSydneyDms = MgrsConverter.parseWgs84OrNull(sydneyDms)
        assertNotNull("Failed to parse '$sydneyDms'", parsedSydneyDms)
        assertEquals(-33.8688, parsedSydneyDms!!.latitude, 1e-4)
        assertEquals(151.2093, parsedSydneyDms.longitude, 1e-4)

        assertNull(MgrsConverter.parseWgs84OrNull("50°27′00.4″N"))
        assertNull(MgrsConverter.parseWgs84OrNull("50°60′00.0″N 30°31′24.2″E"))
        assertNull(MgrsConverter.parseWgs84OrNull("50°27′00.4″N 30°31′24.2″S"))
        assertNull(MgrsConverter.parseWgs84OrNull("50°27′00.4″X 30°31′24.2″E"))

        val parsed =
            listOf(
                "50.4501, 30.5234" to kyiv,
                "50.4501 30.5234" to kyiv,
                "50.4501; 30.5234" to kyiv,
                "50.4501° N, 30.5234° E" to kyiv,
                "N50.4501 E30.5234" to kyiv,
                "-33.8688, 151.2093" to GeoPoint(-33.8688, 151.2093),
                "33.8688 S, 151.2093 E" to GeoPoint(-33.8688, 151.2093),
            )
        parsed.forEach { (raw, expected) ->
            val result = MgrsConverter.parseWgs84OrNull(raw)
            assertNotNull("Failed to parse '$raw'", result)
            assertEquals(expected.latitude, result!!.latitude, 1e-6)
            assertEquals(expected.longitude, result.longitude, 1e-6)
        }

        assertNull(MgrsConverter.parseWgs84OrNull(""))
        assertNull(MgrsConverter.parseWgs84OrNull("91.0, 30.5234"))
        assertNull(MgrsConverter.parseWgs84OrNull("50.4501, 181.0"))
        assertNull(MgrsConverter.parseWgs84OrNull("not coordinates"))
        assertTrue(MgrsConverter.parseWgs84OrNull("50.4501, 30.5234") != null)
    }
}
