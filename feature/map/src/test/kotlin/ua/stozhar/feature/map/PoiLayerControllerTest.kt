package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.database.search.PoiDistance
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory

class PoiLayerControllerTest {
    private val pharmacy = poi("poi/pharmacy", PoiCategory.PHARMACY, 50.4510, 30.5234)
    private val hospital = poi("poi/hospital", PoiCategory.HOSPITAL, 50.4600, 30.5234)
    private val fuel = poi("poi/fuel", PoiCategory.FUEL, 50.4400, 30.5000)

    @Test
    fun startsWithAllFilterCategoriesEnabledAndLayerVisible() {
        val state = PoiLayerController().state.value

        assertEquals(PoiLayerStatus.Idle, state.status)
        assertTrue(state.isLayerVisible)
        assertEquals(PoiDefaults.FILTER_CATEGORY_SET, state.enabledCategories)
        assertEquals(6, state.enabledCategories.size)
        assertTrue(
            state.enabledCategories.containsAll(
                listOf(
                    PoiCategory.HOSPITAL,
                    PoiCategory.PHARMACY,
                    PoiCategory.DRINKING_WATER,
                    PoiCategory.FUEL,
                    PoiCategory.POLICE,
                    PoiCategory.DSNS,
                ),
            ),
        )
        assertTrue(state.clusters.isEmpty())
        assertNull(state.selectedPoi)
        assertTrue(state.nearest.isEmpty())
    }

    @Test
    fun togglesCategoryFiltersAndClosesHiddenSelection() {
        val controller = PoiLayerController()

        controller.selectPoi(pharmacy)
        controller.toggleCategory(PoiCategory.PHARMACY)

        assertFalse(PoiCategory.PHARMACY in controller.state.value.enabledCategories)
        assertNull(controller.state.value.selectedPoi)

        controller.selectPoi(hospital)
        controller.toggleCategory(PoiCategory.DSNS)
        assertEquals(hospital, controller.state.value.selectedPoi)

        controller.toggleCategory(PoiCategory.PHARMACY)
        assertTrue(PoiCategory.PHARMACY in controller.state.value.enabledCategories)
    }

    @Test
    fun hidingLayerClearsClustersAndDisablingSelectedCategoryClosesCard() {
        val controller = PoiLayerController()
        controller.updateClusters(listOf(pharmacy, hospital, fuel), zoomLevel = 6)
        assertEquals(1, controller.state.value.clusters.size)
        assertEquals(3, controller.state.value.visiblePoiCount)

        controller.setLayerVisible(false)
        assertTrue(
            controller.state.value.clusters
                .isEmpty(),
        )
        assertEquals(0, controller.state.value.visiblePoiCount)

        controller.setLayerVisible(true)
        controller.updateClusters(listOf(pharmacy, hospital), zoomLevel = 17)
        controller.selectPoi(fuel)
        controller.setEnabledCategories(setOf(PoiCategory.HOSPITAL))

        assertNull(controller.state.value.selectedPoi)
        assertEquals(setOf(PoiCategory.HOSPITAL), controller.state.value.enabledCategories)
    }

    @Test
    fun updatesStatusNearestAndSelection() {
        val controller = PoiLayerController()

        controller.setStatus(PoiLayerStatus.Importing)
        assertEquals(PoiLayerStatus.Importing, controller.state.value.status)

        controller.setStatus(PoiLayerStatus.Ready(importedCount = 42))
        assertEquals(PoiLayerStatus.Ready(42), controller.state.value.status)

        controller.selectPoi(hospital)
        assertEquals(hospital, controller.state.value.selectedPoi)
        controller.selectPoi(null)
        assertNull(controller.state.value.selectedPoi)

        val nearest = listOf(PoiDistance(pharmacy, distanceMeters = 100.0), PoiDistance(hospital, 1100.0))
        controller.setNearest(nearest)
        assertEquals(nearest, controller.state.value.nearest)

        controller.clearClusters()
        assertTrue(
            controller.state.value.clusters
                .isEmpty(),
        )
    }

    @Test
    fun reSelectingTheSamePoiBumpsSelectionEvent() {
        val controller = PoiLayerController()
        val initialEvent = controller.state.value.selectionEvent

        controller.selectPoi(pharmacy)
        val firstEvent = controller.state.value.selectionEvent
        assertTrue(firstEvent > initialEvent)

        // Re-selecting the same POI keeps the selection but still emits a new
        // event, so the map UI can collapse the filter panel on the re-tap.
        controller.selectPoi(pharmacy)
        assertEquals(pharmacy, controller.state.value.selectedPoi)
        assertTrue(controller.state.value.selectionEvent > firstEvent)

        val eventAfterSelect = controller.state.value.selectionEvent
        controller.selectPoi(null)
        assertNull(controller.state.value.selectedPoi)
        assertEquals(eventAfterSelect, controller.state.value.selectionEvent)

        controller.selectPoi(null)
        assertEquals(eventAfterSelect, controller.state.value.selectionEvent)
    }

    @Test
    fun tracksTruncatedViewportFlagUntilClustersAreClearedOrReplaced() {
        val controller = PoiLayerController()

        controller.updateClusters(listOf(pharmacy, hospital), zoomLevel = 6, truncated = true)
        assertTrue(controller.state.value.isViewportTruncated)

        controller.updateClusters(listOf(pharmacy, hospital), zoomLevel = 6, truncated = false)
        assertFalse(controller.state.value.isViewportTruncated)

        controller.updateClusters(listOf(pharmacy), zoomLevel = 6, truncated = true)
        controller.clearClusters()
        assertFalse(controller.state.value.isViewportTruncated)
        assertTrue(
            controller.state.value.clusters
                .isEmpty(),
        )

        controller.updateClusters(listOf(pharmacy), zoomLevel = 6, truncated = true)
        controller.setLayerVisible(false)
        assertFalse(controller.state.value.isViewportTruncated)
        assertTrue(
            controller.state.value.clusters
                .isEmpty(),
        )
    }

    private fun poi(
        id: String,
        category: PoiCategory,
        latitude: Double,
        longitude: Double,
    ): Poi =
        Poi(
            id = id,
            name = id,
            category = category,
            location = GeoPoint(latitude = latitude, longitude = longitude),
            sourceId = PoiDefaults.SOURCE_ID,
        )
}
