package ua.stozhar.core.database.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FtsQueryTest {
    @Test
    fun `quotes a single term and matches it as a prefix`() {
        assertEquals("\"аптек\"*", FtsQuery.match("аптек"))
    }

    @Test
    fun `quotes every term and makes only the last one a prefix`() {
        assertEquals("\"аптека\" \"Київ\"*", FtsQuery.match("  аптека   Київ  "))
    }

    @Test
    fun `collapses newlines and tabs between terms`() {
        assertEquals("\"пункт\" \"незламності\"*", FtsQuery.match("пункт\n\tнезламності"))
    }

    @Test
    fun `returns null for blank input`() {
        assertNull(FtsQuery.match(""))
        assertNull(FtsQuery.match("   \n\t "))
    }

    @Test
    fun `drops terms without letters or digits`() {
        assertNull(FtsQuery.match("--- *** «»"))
        assertEquals("\"аптека\" \"«Київ»\"*", FtsQuery.match("--- аптека «Київ»"))
    }

    @Test
    fun `neutralizes FTS5 operators by quoting them`() {
        assertEquals("\"аптека\" \"OR\" \"лікарня\"*", FtsQuery.match("аптека OR лікарня"))
        assertEquals("\"name:Київ\"*", FtsQuery.match("name:Київ"))
        assertEquals("\"NEAR(аптека\"*", FtsQuery.match("NEAR(аптека"))
        assertEquals("\"аптека*\"*", FtsQuery.match("аптека*"))
    }

    @Test
    fun `escapes embedded double quotes`() {
        assertEquals("\"місто\"\"Київ\"*", FtsQuery.match("місто\"Київ"))
    }

    @Test
    fun `keeps latin and apostrophes inside terms`() {
        assertEquals("\"п'ятниця\"*", FtsQuery.match("п'ятниця"))
        assertEquals("\"pharmacy\"*", FtsQuery.match("pharmacy"))
    }
}
