package ua.stozhar.core.database.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory

/**
 * Verifies nearest-POI search on real test coordinates in Kyiv.
 *
 * Reference distances use the mean Earth radius of 6,371,008.8 m: one degree
 * of latitude is 111,195.08 m and one degree of longitude at latitude φ is
 * 111,195.08 m · cos(φ).
 */
class NearestPoiSearchTest {
    // Maidan Nezalezhnosti, Kyiv.
    private val center = GeoPoint(latitude = 50.4501, longitude = 30.5234)

    // ~100.1 m north of the center.
    private val pharmacyA =
        poi(id = "poi/a", name = "Аптека «Дніпро»", category = PoiCategory.PHARMACY, lat = 50.4510, lon = 30.5234)

    // ~218.9 m north-east of the center.
    private val pharmacyC =
        poi(id = "poi/c", name = "Аптека «Здоров'я»", category = PoiCategory.PHARMACY, lat = 50.4520, lon = 30.5242)

    // ~1100.8 m north of the center.
    private val hospitalB =
        poi(
            id = "poi/b",
            name = "Лікарня швидкої допомоги",
            category = PoiCategory.HOSPITAL,
            lat = 50.4600,
            lon = 30.5234,
        )

    // ~2014 m south-west of the center.
    private val fuelD =
        poi(id = "poi/d", name = "АЗС", category = PoiCategory.FUEL, lat = 50.4400, lon = 30.5000)

    private val allPois = listOf(hospitalB, fuelD, pharmacyC, pharmacyA)

    @Test
    fun haversineMatchesKnownEarthDistances() {
        val oneDegreeLatitude =
            NearestPoiSearch.haversineMeters(GeoPoint(50.0, 30.0), GeoPoint(51.0, 30.0))
        assertEquals(111_195.08, oneDegreeLatitude, 0.05)

        val oneDegreeLongitudeAt50 =
            NearestPoiSearch.haversineMeters(GeoPoint(50.0, 30.0), GeoPoint(50.0, 31.0))
        val expected = 111_195.08 * kotlin.math.cos(Math.toRadians(50.0))
        // The great-circle arc differs slightly from the flat-earth approximation at this span.
        assertEquals(expected, oneDegreeLongitudeAt50, 2.0)

        assertEquals(0.0, NearestPoiSearch.haversineMeters(center, center), 0.0)
        assertEquals(
            NearestPoiSearch.haversineMeters(center, pharmacyC.location),
            NearestPoiSearch.haversineMeters(pharmacyC.location, center),
            1e-9,
        )
    }

    @Test
    fun nearestRanksPoisByDistanceFromTestCoordinates() {
        val ranked = NearestPoiSearch.nearest(allPois, center)

        assertEquals(listOf("poi/a", "poi/c", "poi/b", "poi/d"), ranked.map { it.poi.id })
        assertEquals(100.08, ranked[0].distanceMeters, 0.05)
        assertEquals(1100.83, ranked[2].distanceMeters, 0.05)
        val expectedPharmacyC =
            kotlin.math.hypot(0.0019 * 111_195.08, 0.0008 * 111_195.08 * kotlin.math.cos(Math.toRadians(50.45)))
        assertEquals(expectedPharmacyC, ranked[1].distanceMeters, 0.5)
        assertTrue(ranked[3].distanceMeters > 1900.0 && ranked[3].distanceMeters < 2100.0)
    }

    @Test
    fun nearestHonoursLimitCategoryAndRadius() {
        assertEquals(
            listOf("poi/a", "poi/c"),
            NearestPoiSearch.nearest(allPois, center, limit = 2).map { it.poi.id },
        )

        val pharmacies =
            NearestPoiSearch.nearest(allPois, center, categories = setOf(PoiCategory.PHARMACY))
        assertEquals(listOf("poi/a", "poi/c"), pharmacies.map { it.poi.id })

        val within300m = NearestPoiSearch.nearest(allPois, center, maxDistanceMeters = 300.0)
        assertEquals(listOf("poi/a", "poi/c"), within300m.map { it.poi.id })

        val closePharmacy =
            NearestPoiSearch.nearest(
                pois = allPois,
                center = center,
                categories = setOf(PoiCategory.PHARMACY),
                maxDistanceMeters = 150.0,
            )
        assertEquals(listOf("poi/a"), closePharmacy.map { it.poi.id })

        assertTrue(
            NearestPoiSearch
                .nearest(
                    allPois,
                    center,
                    categories = setOf(PoiCategory.DSNS),
                ).isEmpty(),
        )
    }

    @Test
    fun nearestBreaksEqualDistancesByPoiId() {
        val first = poi("poi/b", "Б", PoiCategory.DSNS, lat = 50.4510, lon = 30.5234)
        val second = poi("poi/a", "А", PoiCategory.POLICE, lat = 50.4510, lon = 30.5234)

        val ranked = NearestPoiSearch.nearest(listOf(first, second), center)

        assertEquals(listOf("poi/a", "poi/b"), ranked.map { it.poi.id })
    }

    @Test
    fun boundingBoxContainsEveryPoiWithinRadius() {
        val nearBox = NearestPoiSearch.boundingBox(center, radiusMeters = 300.0)
        assertTrue(nearBox.contains(pharmacyA.location))
        assertTrue(nearBox.contains(pharmacyC.location))
        assertFalse(nearBox.contains(hospitalB.location))
        assertFalse(nearBox.contains(fuelD.location))

        val wideBox = NearestPoiSearch.boundingBox(center, radiusMeters = 1500.0)
        assertTrue(wideBox.contains(hospitalB.location))
        assertFalse(wideBox.contains(fuelD.location))

        val latitudeSpan = nearBox.maxLatitude - nearBox.minLatitude
        val longitudeSpan = nearBox.maxLongitude - nearBox.minLongitude
        assertTrue("Longitude span must exceed latitude span at 50°N", longitudeSpan > latitudeSpan)

        // Every POI inside the radius reported by the ranking is inside the box.
        val ranked = NearestPoiSearch.nearest(allPois, center, maxDistanceMeters = 1500.0)
        assertTrue(ranked.all { wideBox.contains(it.poi.location) })
    }

    @Test
    fun boundingBoxClampsAtExtremeLatitudes() {
        val northPoleBox = NearestPoiSearch.boundingBox(GeoPoint(90.0, 0.0), radiusMeters = 5_000.0)
        assertEquals(GeoPoint.MAX_LATITUDE, northPoleBox.maxLatitude, 0.0)
        assertTrue(northPoleBox.minLatitude < GeoPoint.MAX_LATITUDE)
        assertEquals(GeoPoint.MAX_LONGITUDE, northPoleBox.maxLongitude, 0.0)
        assertEquals(GeoPoint.MIN_LONGITUDE, northPoleBox.minLongitude, 0.0)
    }

    @Test
    fun rejectsInvalidSearchArguments() {
        assertThrows(IllegalArgumentException::class.java) {
            NearestPoiSearch.nearest(allPois, center, limit = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            NearestPoiSearch.nearest(allPois, center, maxDistanceMeters = -1.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            NearestPoiSearch.boundingBox(center, radiusMeters = -5.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            NearestPoiSearch.boundingBox(center, radiusMeters = Double.NaN)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeoBounds(minLatitude = 50.0, maxLatitude = 49.0, minLongitude = 30.0, maxLongitude = 31.0)
        }
    }

    private fun poi(
        id: String,
        name: String,
        category: PoiCategory,
        lat: Double,
        lon: Double,
    ): Poi =
        Poi(
            id = id,
            name = name,
            category = category,
            location = GeoPoint(latitude = lat, longitude = lon),
            sourceId = "mapsforge-poi-ukraine",
        )
}
