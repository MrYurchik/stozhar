package ua.stozhar.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DataSourceTest {
    @Test
    fun `accepts remote sources with URL and metadata`() {
        val source =
            DataSource(
                id = "map_ukraine",
                type = SourceType.HTTP_FILE,
                url = "https://download.mapsforge.org/maps/v5/europe/ukraine.map",
                updateSignal = UpdateSignal.HTTP_ETAG,
                license = "ODbL",
                attribution = "OpenStreetMap contributors",
            )
        assertEquals("map_ukraine", source.id)
        assertEquals(SourceType.HTTP_FILE, source.type)
        assertEquals(UpdateSignal.HTTP_ETAG, source.updateSignal)
    }

    @Test
    fun `allows bundled source without URL`() {
        val source =
            DataSource(
                id = "guides",
                type = SourceType.BUNDLED,
                updateSignal = UpdateSignal.APP_VERSION,
            )
        assertEquals(SourceType.BUNDLED, source.type)
    }

    @Test
    fun `rejects blank id and missing remote URL`() {
        assertThrows(IllegalArgumentException::class.java) {
            DataSource(id = " ", type = SourceType.BUNDLED, updateSignal = UpdateSignal.APP_VERSION)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DataSource(id = "map_ukraine", type = SourceType.HTTP_FILE, updateSignal = UpdateSignal.HTTP_ETAG)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DataSource(
                id = "map_ukraine",
                type = SourceType.HTTP_FILE,
                url = " ",
                updateSignal = UpdateSignal.HTTP_ETAG,
            )
        }
    }

    @Test
    fun `covers all source types and update signals`() {
        assertEquals(5, SourceType.entries.size)
        assertEquals(6, UpdateSignal.entries.size)
    }
}
