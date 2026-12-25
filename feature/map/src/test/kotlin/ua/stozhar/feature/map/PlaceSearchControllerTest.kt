package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GeoPoint

class PlaceSearchControllerTest {
    @Test
    fun `tracks query, results, error and clear transitions`() {
        val controller = PlaceSearchController()
        assertEquals("", controller.state.value.query)
        assertTrue(
            controller.state.value.results
                .isEmpty(),
        )

        controller.onQueryChange("Кам’янець")
        controller.setSearching(true)
        assertTrue(controller.state.value.isSearching)

        val settlement =
            PlaceSearchResult.Settlement(
                id = 707500L,
                name = "Кам’янець-Подільський",
                featureCode = "PPLA2",
                admin1Code = "09",
                population = 97908L,
                location = GeoPoint(48.68056, 26.58056),
            )
        controller.setResults(listOf(settlement))
        assertFalse(controller.state.value.isSearching)
        assertEquals(1, controller.state.value.results.size)

        controller.setError("boom")
        assertEquals("boom", controller.state.value.lastError)
        assertTrue(
            controller.state.value.results
                .isEmpty(),
        )

        controller.clearQuery()
        assertEquals("", controller.state.value.query)
        assertNull(controller.state.value.lastError)
        assertFalse(controller.state.value.isSearching)
    }

    @Test
    fun `clearing query text immediately clears stale results`() {
        val controller = PlaceSearchController()
        controller.setResults(
            listOf(
                PlaceSearchResult.Coordinates(
                    point = GeoPoint(50.4501, 30.5234),
                    formattedWgs84 = "50.45010, 30.52340",
                    formattedMgrs = "36U UA 24234 90456",
                    isMgrsInput = false,
                ),
            ),
        )
        controller.onQueryChange("   ")
        assertTrue(
            controller.state.value.results
                .isEmpty(),
        )
    }
}
