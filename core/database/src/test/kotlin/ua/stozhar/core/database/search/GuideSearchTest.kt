package ua.stozhar.core.database.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GuideDomain

class GuideSearchTest {
    @Test
    fun blankQueryReturnsNull() {
        assertNull(GuideSearch.query("   "))
        assertNull(GuideSearch.query("...!!!"))
    }

    @Test
    fun queryWithoutDomainOrdersCriticalFirstAndUsesFts5() {
        val query = GuideSearch.query("турнікет")
        assertNotNull(query)
        assertTrue(query!!.sql.contains("guides_fts MATCH ?"))
        assertTrue(query.sql.contains("ORDER BY guides.critical DESC"))
    }

    @Test
    fun queryWithDomainFiltersByDomainKey() {
        val query = GuideSearch.query("кровотеч", domain = GuideDomain.MEDICINE, limit = 10)
        assertNotNull(query)
        assertTrue(query!!.sql.contains("guides.domain = ?"))
        assertEquals(3, query.argCount)
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonPositiveLimitThrows() {
        GuideSearch.query("вода", limit = 0)
    }
}
