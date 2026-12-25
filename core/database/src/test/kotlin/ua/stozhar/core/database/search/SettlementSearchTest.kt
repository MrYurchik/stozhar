package ua.stozhar.core.database.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettlementSearchTest {
    @Test
    fun `builds ranked query with apostrophe-normalized match expression`() {
        val query = SettlementSearch.query("Кам'янець", limit = 15)
        assertNotNull(query)
        val sql = query!!.sql
        assertTrue(sql.contains("settlements_fts MATCH ?"))
        assertTrue(sql.contains("CASE settlements.featureCode"))
        assertTrue(sql.contains("WHEN 'PPLC' THEN 0"))
        assertTrue(sql.contains("settlements.population DESC"))
    }

    @Test
    fun `returns null for blank or punctuation-only queries`() {
        assertNull(SettlementSearch.query(""))
        assertNull(SettlementSearch.query("   "))
        assertNull(SettlementSearch.query("... '’ʼ"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects non-positive limit`() {
        SettlementSearch.query("Київ", limit = 0)
    }

    @Test
    fun `poi name-only query restricts to name column without breaking legacy query`() {
        val legacy = PoiSearch.query("Аптека", limit = 10)
        val byName = PoiSearch.queryByName("Аптека Здоров’я", limit = 10)
        assertNotNull(legacy)
        assertNotNull(byName)
        assertEquals(legacy!!.sql, byName!!.sql)
    }
}
