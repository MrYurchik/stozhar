package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.model.ShelterKind

class ShelterDeduplicatorTest {
    @Test
    fun mergesMunicipalAndMinistryDuplicatePreferringMunicipalAndFillingMissingFields() {
        val municipal =
            Shelter(
                id = "kyiv-shelters:1",
                name = "Найпростіше укриття",
                kind = ShelterKind.SIMPLE_SHELTER,
                location = GeoPoint(50.45010, 30.52340),
                address = "вул. Хрещатик, 1",
                capacity = 150,
                sourceId = ShelterSourceRegistry.ID_KYIV_SHELTERS,
                sourcePublisher = "Kyiv City",
                sourceUrl = "https://data.gov.ua/dataset/16026e7a-65dc-48cb-98ec-51fd702b8ef8",
                datasetDate = "2026-12-23",
            )
        val ministry =
            Shelter(
                id = "mininfra-barrier-free:99",
                name = "Укриття з моніторингу",
                kind = ShelterKind.MONITORING_SHELTER,
                location = GeoPoint(50.45020, 30.52345),
                address = "вулиця Хрещатик 1",
                phone = "+380441112233",
                accessible = true,
                sourceId = ShelterSourceRegistry.ID_MININFRA_BARRIER_FREE,
                sourcePublisher = "Mininfrastructure",
                sourceUrl = "https://data.gov.ua/dataset/38997a1f-2e86-4bd7-9054-cd9cd206d825",
                datasetDate = "2025-11-12",
                isMonitoringSnapshot = true,
            )

        val result = ShelterDeduplicator.deduplicate(listOf(ministry, municipal))
        assertEquals(1, result.shelters.size)
        assertEquals(1, result.mergedDuplicateCount)
        val merged = result.shelters.first()
        assertEquals(ShelterSourceRegistry.ID_KYIV_SHELTERS, merged.sourceId)
        assertEquals(150, merged.capacity)
        assertEquals("+380441112233", merged.phone)
        assertEquals(true, merged.accessible)
        assertEquals(listOf(ShelterSourceRegistry.ID_MININFRA_BARRIER_FREE), merged.mergedSourceIds)
    }

    @Test
    fun doesNotMergeShelterWithInvincibilityPointAtSameCoordinates() {
        val shelter =
            Shelter(
                id = "kyiv-shelters:2",
                name = "Укриття",
                kind = ShelterKind.SIMPLE_SHELTER,
                location = GeoPoint(50.4501, 30.5234),
                address = "вул. Хрещатик, 1",
                sourceId = ShelterSourceRegistry.ID_KYIV_SHELTERS,
                sourcePublisher = "Kyiv",
                sourceUrl = "https://data.gov.ua/dataset/16026e7a-65dc-48cb-98ec-51fd702b8ef8",
                datasetDate = "2026-12-23",
            )
        val point =
            shelter.copy(
                id = "kyiv-invincibility:2",
                kind = ShelterKind.INVINCIBILITY_POINT,
                sourceId = ShelterSourceRegistry.ID_KYIV_INVINCIBILITY,
            )

        val result = ShelterDeduplicator.deduplicate(listOf(shelter, point))
        assertEquals(2, result.shelters.size)
        assertEquals(0, result.mergedDuplicateCount)
    }

    @Test
    fun keepsRecordsFartherThanFiftyMetersSeparate() {
        val first =
            Shelter(
                id = "kyiv-shelters:1",
                name = "A",
                kind = ShelterKind.SIMPLE_SHELTER,
                location = GeoPoint(50.4500, 30.5234),
                address = "вул. Хрещатик, 1",
                sourceId = ShelterSourceRegistry.ID_KYIV_SHELTERS,
                sourcePublisher = "Kyiv",
                sourceUrl = "https://data.gov.ua/dataset/16026e7a-65dc-48cb-98ec-51fd702b8ef8",
                datasetDate = "2026-12-23",
            )
        val second = first.copy(id = "kyiv-shelters:2", location = GeoPoint(50.4510, 30.5234))

        val result = ShelterDeduplicator.deduplicate(listOf(first, second))
        assertEquals(2, result.shelters.size)
        assertTrue(result.mergedDuplicateCount == 0)
    }

    @Test
    fun mergesKyivLatitudeBoundaryPairAcrossPreviousTwoCellGap() {
        val first =
            Shelter(
                id = "kyiv-shelters:a",
                name = "A",
                kind = ShelterKind.SIMPLE_SHELTER,
                location = GeoPoint(50.45, 30.000599),
                address = "вул. Хрещатик, 1",
                sourceId = ShelterSourceRegistry.ID_KYIV_SHELTERS,
                sourcePublisher = "Kyiv",
                sourceUrl = "https://data.gov.ua/dataset/16026e7a-65dc-48cb-98ec-51fd702b8ef8",
                datasetDate = "2026-12-23",
            )
        val second = first.copy(id = "kyiv-shelters:b", location = GeoPoint(50.45, 30.001201))

        val result = ShelterDeduplicator.deduplicate(listOf(first, second))
        assertEquals(1, result.shelters.size)
        assertEquals(1, result.mergedDuplicateCount)
    }
}
