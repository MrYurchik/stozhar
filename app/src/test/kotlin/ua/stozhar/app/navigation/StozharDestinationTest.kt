package ua.stozhar.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StozharDestinationTest {
    @Test
    fun `bottom tabs follow the required order`() {
        assertEquals(
            listOf("home", "map", "library", "assistant", "tools"),
            StozharTopLevelDestination.entries.map { it.route },
        )
    }

    @Test
    fun `routes labels and icons are distinct`() {
        val destinations = StozharTopLevelDestination.entries
        assertEquals(destinations.size, destinations.map { it.route }.toSet().size)
        assertEquals(destinations.size, destinations.map { it.labelRes }.toSet().size)
        assertEquals(destinations.size, destinations.map { it.iconRes }.toSet().size)
    }

    @Test
    fun `about is a secondary route outside the bottom bar`() {
        assertEquals("about", ABOUT_ROUTE)
        assertTrue(StozharTopLevelDestination.entries.none { it.route == ABOUT_ROUTE })
    }

    @Test
    fun `packs is a secondary route outside the bottom bar`() {
        assertEquals("packs", PACKS_ROUTE)
        assertTrue(StozharTopLevelDestination.entries.none { it.route == PACKS_ROUTE })
    }
}
