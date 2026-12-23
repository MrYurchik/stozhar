package ua.stozhar.core.database.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory

class PoiEntityTest {
    @Test
    fun `round trips a poi through the database entity`() {
        val poi =
            Poi(
                id = "node/42",
                name = "Аптека",
                category = PoiCategory.PHARMACY,
                location = GeoPoint(50.4501, 30.5234),
                sourceId = "osm_poi_ukraine",
                address = "Kyiv",
                phone = "+380****0000",
                openingHours = "Mo-Su 08:00-20:00",
            )

        assertEquals(poi, poi.toEntity().toModel())
    }

    @Test
    fun `keeps optional fields empty when the source has none`() {
        val poi =
            Poi(
                id = "node/7",
                name = "",
                category = PoiCategory.DRINKING_WATER,
                location = GeoPoint(49.8397, 24.0297),
            )

        val entity = poi.toEntity()
        assertNull(entity.sourceId)
        assertNull(entity.address)
        assertEquals(poi, entity.toModel())
    }
}
