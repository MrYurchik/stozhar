package ua.stozhar.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PoiTest {
    @Test
    fun `creates a named poi with provenance fields`() {
        val poi =
            Poi(
                id = "node/123",
                name = "City pharmacy",
                category = PoiCategory.PHARMACY,
                location = GeoPoint(50.4501, 30.5234),
                sourceId = "osm_poi_ukraine",
                address = "Kyiv",
                phone = "+380000000000",
                openingHours = "Mo-Su 08:00-20:00",
            )
        assertEquals("node/123", poi.id)
        assertEquals(PoiCategory.PHARMACY, poi.category)
        assertEquals("osm_poi_ukraine", poi.sourceId)
    }

    @Test
    fun `allows unnamed poi`() {
        val poi =
            Poi(
                id = "node/456",
                name = "",
                category = PoiCategory.DRINKING_WATER,
                location = GeoPoint(49.8397, 24.0297),
            )
        assertEquals("", poi.name)
        assertEquals(null, poi.sourceId)
    }

    @Test
    fun `rejects blank id and blank source id`() {
        assertThrows(IllegalArgumentException::class.java) {
            Poi(id = " ", name = "Test", category = PoiCategory.OTHER, location = GeoPoint(50.0, 30.0))
        }
        assertThrows(IllegalArgumentException::class.java) {
            Poi(
                id = "node/1",
                name = "Test",
                category = PoiCategory.OTHER,
                location = GeoPoint(50.0, 30.0),
                sourceId = " ",
            )
        }
    }

    @Test
    fun `covers required poi categories`() {
        val categories = PoiCategory.entries.toSet()
        assertEquals(
            setOf(
                PoiCategory.HOSPITAL,
                PoiCategory.PHARMACY,
                PoiCategory.DRINKING_WATER,
                PoiCategory.FUEL,
                PoiCategory.POLICE,
                PoiCategory.DSNS,
                PoiCategory.SHELTER,
                PoiCategory.OTHER,
            ),
            categories,
        )
    }
}
