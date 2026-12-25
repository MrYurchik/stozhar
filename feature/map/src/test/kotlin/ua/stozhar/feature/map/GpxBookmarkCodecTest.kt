package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GeoPoint

class GpxBookmarkCodecTest {
    @Test
    fun roundTripPreservesAllBookmarkFields() {
        val originals =
            listOf(
                MapBookmark(
                    id = "bm-uuid-1",
                    name = "Джерело «Кам’янець» & <Вода> \"Чиста\" '1'",
                    point = GeoPoint(latitude = 50.450100123456, longitude = 30.523400987654),
                    note = "Перший рядок\nДругий рядок з ʼапострофомʼ & <тегом>",
                    elevationMeters = 185.75,
                    category = BookmarkCategory.WATER,
                    symbol = "drinking_water",
                    colorHex = "#29B6F6",
                    createdAtEpochMs = 1798180000123L,
                    updatedAtEpochMs = 1798180500987L,
                ),
                MapBookmark(
                    id = "bm-uuid-2",
                    name = "Пункт збору",
                    point = GeoPoint(latitude = 49.839683, longitude = 24.029717),
                    note = "",
                    elevationMeters = null,
                    category = BookmarkCategory.SHELTER,
                    symbol = null,
                    colorHex = null,
                    createdAtEpochMs = 1798000000000L,
                    updatedAtEpochMs = 1798000000000L,
                ),
                MapBookmark(
                    id = "bm-uuid-3",
                    name = "Небезпечна ділянка",
                    point = GeoPoint(latitude = 48.6208, longitude = 22.2879),
                    note = null,
                    elevationMeters = 0.0,
                    category = BookmarkCategory.DANGER,
                    symbol = "alert",
                    colorHex = "#FF5252",
                    createdAtEpochMs = 1798100000000L,
                    updatedAtEpochMs = 1798150000000L,
                ),
            )

        val xml = GpxBookmarkCodec.export(originals, exportedAtEpochMs = 1798181000000L)
        val result = GpxBookmarkCodec.import(xml, nowEpochMs = 1798999999999L)

        assertTrue("Expected Success, got $result", result is GpxImportResult.Success)
        val success = result as GpxImportResult.Success
        assertEquals(0, success.skippedCount)
        assertEquals(originals, success.bookmarks)
    }

    @Test
    fun emptyBookmarkListRoundTrips() {
        val xml = GpxBookmarkCodec.export(emptyList(), exportedAtEpochMs = 1798181000000L)
        val result = GpxBookmarkCodec.import(xml)
        assertTrue(result is GpxImportResult.Success)
        val success = result as GpxImportResult.Success
        assertEquals(0, success.skippedCount)
        assertTrue(success.bookmarks.isEmpty())
    }

    @Test
    fun importsExternalGpxWithoutStozharExtensions() {
        val xml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="ExternalApp" xmlns="http://www.topografix.com/GPX/1/1">
              <wpt lat="50.45" lon="30.52">
                <ele>179.0</ele>
                <time>2026-12-20T12:00:00Z</time>
                <name>Kyiv Center</name>
                <cmt>Comment fallback</cmt>
                <sym>flag</sym>
                <type>medical</type>
              </wpt>
              <wpt lat="999.0" lon="30.52">
                <name>Invalid lat</name>
              </wpt>
            </gpx>
            """.trimIndent()

        var counter = 0
        val result =
            GpxBookmarkCodec.import(
                xml = xml,
                nowEpochMs = 1798180000000L,
                idGenerator = { "gen-${++counter}" },
            )

        assertTrue(result is GpxImportResult.Success)
        val success = result as GpxImportResult.Success
        assertEquals(1, success.skippedCount)
        assertEquals(1, success.bookmarks.size)
        val bm = success.bookmarks.first()
        assertEquals("gen-1", bm.id)
        assertEquals("Kyiv Center", bm.name)
        assertEquals("Comment fallback", bm.note)
        assertEquals(179.0, bm.elevationMeters!!, 0.0001)
        assertEquals(BookmarkCategory.MEDICAL, bm.category)
        assertEquals("flag", bm.symbol)
        assertEquals(null, bm.colorHex)
    }

    @Test
    fun rejectsInvalidOrEmptyOrNonGpxXml() {
        assertTrue(GpxBookmarkCodec.import("   ") is GpxImportResult.Error)
        assertTrue(GpxBookmarkCodec.import("<not-gpx/>") is GpxImportResult.Error)
        assertTrue(GpxBookmarkCodec.import("<gpx><wpt></gpx>") is GpxImportResult.Error)
    }

    @Test
    fun entityModelMappingRoundTrips() {
        val original =
            MapBookmark(
                id = "entity-1",
                name = "Стоянка",
                point = GeoPoint(latitude = 48.1603, longitude = 24.5003),
                note = "Говерла",
                elevationMeters = 2061.0,
                category = BookmarkCategory.CAMP,
                symbol = "tent",
                colorHex = "#AB47BC",
                createdAtEpochMs = 1798100000000L,
                updatedAtEpochMs = 1798100005000L,
            )
        assertEquals(original, original.toEntity().toBookmark())
    }

    @Test
    fun resolveBookmarkColorPrefersValidHexAndFallsBackToCategory() {
        val withHex =
            MapBookmark(
                id = "1",
                name = "A",
                point = GeoPoint(50.0, 30.0),
                category = BookmarkCategory.WATER,
                colorHex = "#112233",
                createdAtEpochMs = 0L,
                updatedAtEpochMs = 0L,
            )
        assertEquals(0xFF112233.toInt(), BookmarkMarkerLayer.resolveBookmarkColor(withHex))

        val invalidHex = withHex.copy(colorHex = "not-a-hex")
        assertEquals(BookmarkCategory.WATER.colorArgb, BookmarkMarkerLayer.resolveBookmarkColor(invalidHex))
    }
}
