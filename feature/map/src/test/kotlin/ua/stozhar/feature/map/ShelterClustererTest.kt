package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.model.ShelterKind

class ShelterClustererTest {
    @Test
    fun groupsNearbySheltersAtLowZoomAndSeparatesAtHighZoom() {
        val s1 = shelter("1", 50.4500, 30.5230, ShelterKind.PROTECTIVE_STRUCTURE)
        val s2 = shelter("2", 50.4505, 30.5235, ShelterKind.SIMPLE_SHELTER)
        val low = ShelterClusterer.cluster(listOf(s1, s2), zoomLevel = 10)
        assertEquals(1, low.size)
        assertFalse(low.first().isSingle)
        assertEquals(ShelterKind.PROTECTIVE_STRUCTURE, low.first().dominantKind)

        val high = ShelterClusterer.cluster(listOf(s1, s2), zoomLevel = 18)
        assertEquals(2, high.size)
        assertTrue(high.all { it.isSingle })
    }

    private fun shelter(
        id: String,
        lat: Double,
        lon: Double,
        kind: ShelterKind,
    ): Shelter =
        Shelter(
            id = id,
            name = id,
            kind = kind,
            location = GeoPoint(lat, lon),
            sourceId = ShelterSourceRegistry.ID_KYIV_SHELTERS,
            sourcePublisher = "Kyiv",
            sourceUrl = "https://data.gov.ua/dataset/16026e7a-65dc-48cb-98ec-51fd702b8ef8",
            datasetDate = "2026-12-23",
        )
}
