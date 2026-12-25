package ua.stozhar.core.database.geonames

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

class GeoNamesParserTest {
    @Test
    fun `parses populated place and prefers ukrainian display name`() {
        val line =
            listOf(
                "703448",
                "Kyiv",
                "Kyiv",
                "Kiev,Киев,Київ,Kyiw",
                "50.45466",
                "30.5238",
                "P",
                "PPLC",
                "UA",
                "",
                "12",
                "",
                "",
                "",
                "2952301",
                "",
                "179",
                "Europe/Kyiv",
                "2026-01-01",
            ).joinToString("\t")

        val settlement = GeoNamesParser.parseLine(line)
        assertNotNull(settlement)
        assertEquals(703448L, settlement!!.id)
        assertEquals("Київ", settlement.name)
        assertEquals("Kyiv", settlement.asciiName)
        assertEquals("PPLC", settlement.featureCode)
        assertEquals("12", settlement.admin1Code)
        assertEquals(2952301L, settlement.population)
        assertEquals(50.45466, settlement.latitude, 1e-5)
        assertEquals(30.5238, settlement.longitude, 1e-5)
        assertTrue(settlement.searchText.contains("київ"))
        assertTrue(settlement.searchText.contains("kyiv"))
    }

    @Test
    fun `preserves apostrophe settlement display name and folds apostrophes in searchText`() {
        val line =
            listOf(
                "707500",
                "Kamyanets-Podilskyy",
                "Kamyanets-Podilskyy",
                "Кам’янець-Подільський,Каменец-Подольский",
                "48.68056",
                "26.58056",
                "P",
                "PPLA2",
                "UA",
                "",
                "09",
                "",
                "",
                "",
                "97908",
            ).joinToString("\t")

        val settlement = GeoNamesParser.parseLine(line)
        assertNotNull(settlement)
        assertEquals("Кам’янець-Подільський", settlement!!.name)
        assertTrue(settlement.searchText.contains("камянець"))
        assertTrue(settlement.searchText.contains("подільський"))
        assertTrue(settlement.searchText.contains("kamyanets"))
    }

    @Test
    fun `skips non-populated feature classes and invalid coordinates`() {
        val hydroLine =
            listOf("1", "Dnipro", "Dnipro", "Дніпро", "48.5", "35.0", "H", "STM", "UA", "", "", "", "", "", "0")
                .joinToString("\t")
        val badCoordLine =
            listOf("2", "Broken", "Broken", "", "99.0", "30.0", "P", "PPL", "UA", "", "", "", "", "", "0")
                .joinToString("\t")

        assertNull(GeoNamesParser.parseLine(hydroLine))
        assertNull(GeoNamesParser.parseLine(badCoordLine))
        assertNull(GeoNamesParser.parseLine(""))
        assertNull(GeoNamesParser.parseLine("too\tfew\tcolumns"))
    }

    @Test
    fun `parseStream keeps only valid populated places`() {
        val lviv =
            listOf(
                "702550",
                "Lviv",
                "Lviv",
                "Львів",
                "49.83826",
                "24.02324",
                "P",
                "PPLA",
                "UA",
                "",
                "15",
                "",
                "",
                "",
                "717273",
            ).joinToString("\t")
        val river =
            listOf(
                "10",
                "River",
                "River",
                "",
                "49.0",
                "24.0",
                "H",
                "STM",
                "UA",
                "",
                "15",
                "",
                "",
                "",
                "0",
            ).joinToString("\t")
        val content = "$lviv\n$river"

        val results = GeoNamesParser.parseStream(ByteArrayInputStream(content.toByteArray(StandardCharsets.UTF_8)))
        assertEquals(1, results.size)
        assertEquals("Львів", results.first().name)
    }
}
