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
                "706950",
                "Kamyanets-Podilskyi",
                "Kamyanets-Podilskyi",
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
                "109000",
            ).joinToString("\t")

        val settlement = GeoNamesParser.parseLine(line)
        assertNotNull(settlement)
        assertEquals("Кам’янець-Подільський", settlement!!.name)
        assertTrue(settlement.searchText.contains("камянець"))
        assertTrue(settlement.searchText.contains("подільський"))
        assertTrue(settlement.searchText.contains("kamyanets"))
    }

    @Test
    fun `uses authoritative ukrainian names for real UA txt alternate orderings`() {
        val cases =
            listOf(
                Triple("698740", "Odesa", "Коцюбіїв,Одеса,Одесса,敖德薩") to "Одеса",
                Triple("709717", "Donetsk", "Данецк,Донбас-сіті,Донецк,Донецьк,頓涅茨克") to "Донецьк",
                Triple("702658", "Luhansk", "Ворошиловград,Луганск,Луганськ,卢甘斯克") to "Луганськ",
                Triple("710735", "Chernihiv", "Чарнігаў,Чернигов,Чернігів,切尔尼戈夫") to "Чернігів",
                Triple("693805", "Simferopol", "Акмәсҗит,Ақмешіт,Симферополь,Сімферополь,辛菲罗波尔") to "Сімферополь",
                Triple("693468", "Slovyansk", "Славянск,Славјанск,Слов'янськ,Словяньск,斯拉維揚斯克") to "Слов'янськ",
            )
        cases.forEach { (input, expectedUk) ->
            val (id, ascii, alts) = input
            val line =
                listOf(id, ascii, ascii, alts, "48.0", "35.0", "P", "PPLA", "UA", "", "01", "", "", "", "100000")
                    .joinToString("\t")
            val settlement = GeoNamesParser.parseLine(line)
            assertNotNull("Expected settlement for $ascii", settlement)
            assertEquals("Unexpected display name for $ascii", expectedUk, settlement!!.name)
        }
    }

    @Test
    fun `excludes russian-only and non-latin alternates from searchText`() {
        val line =
            listOf(
                "999999999",
                "TestCity",
                "TestCity",
                "TestCity,Сыктывкар,одесса ош,敖德薩,אודסה,Тестсіті",
                "50.0",
                "30.0",
                "P",
                "PPL",
                "UA",
                "",
                "12",
                "",
                "",
                "",
                "1000",
            ).joinToString("\t")
        val settlement = GeoNamesParser.parseLine(line, ukrainianNames = emptyMap())
        assertNotNull(settlement)
        assertEquals("Тестсіті", settlement!!.name)
        assertTrue(settlement.searchText.contains("testcity"))
        assertTrue(!settlement.searchText.contains("сыктывкар"))
        assertTrue(!settlement.searchText.contains("敖德薩"))
        assertTrue(!settlement.searchText.contains("אודסה"))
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
