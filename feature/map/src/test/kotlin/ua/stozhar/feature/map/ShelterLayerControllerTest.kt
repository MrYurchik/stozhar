package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.model.ShelterKind

class ShelterLayerControllerTest {
    @Test
    fun togglingOffSelectedKindClearsSelectedShelter() {
        val controller = ShelterLayerController()
        val sample =
            Shelter(
                id = "s1",
                name = "Укриття",
                kind = ShelterKind.PROTECTIVE_STRUCTURE,
                location = GeoPoint(50.45, 30.52),
                sourceId = ShelterSourceRegistry.ID_KYIV_SHELTERS,
                sourcePublisher = "Kyiv",
                sourceUrl = "https://data.gov.ua/dataset/16026e7a-65dc-48cb-98ec-51fd702b8ef8",
                datasetDate = "2026-12-23",
            )
        controller.selectShelter(sample)
        assertEquals(1L, controller.state.value.selectionEvent)
        controller.selectShelter(sample)
        assertEquals(2L, controller.state.value.selectionEvent)

        controller.toggleKind(ShelterKind.PROTECTIVE_STRUCTURE)
        assertNull(controller.state.value.selectedShelter)
        assertTrue(ShelterKind.PROTECTIVE_STRUCTURE !in controller.state.value.enabledKinds)
    }

    @Test
    fun hidingLayerClearsClustersSelectionAndTruncation() {
        val controller = ShelterLayerController()
        val sample =
            Shelter(
                id = "s1",
                name = "Укриття",
                kind = ShelterKind.SIMPLE_SHELTER,
                location = GeoPoint(50.45, 30.52),
                sourceId = ShelterSourceRegistry.ID_KYIV_SHELTERS,
                sourcePublisher = "Kyiv",
                sourceUrl = "https://data.gov.ua/dataset/16026e7a-65dc-48cb-98ec-51fd702b8ef8",
                datasetDate = "2026-12-23",
            )
        controller.updateClusters(listOf(sample), zoomLevel = 12, truncated = true)
        controller.selectShelter(sample)
        controller.setLayerVisible(false)

        assertTrue(
            controller.state.value.clusters
                .isEmpty(),
        )
        assertNull(controller.state.value.selectedShelter)
        assertEquals(false, controller.state.value.isViewportTruncated)
    }
}
