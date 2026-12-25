package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.MgrsConverter

class CoordinateSearchParserTest {
    @Test
    fun `parses decimal degree coordinates`() {
        val result = CoordinateSearchParser.parse("50.4501, 30.5234")
        assertNotNull(result)
        assertFalse(result!!.isMgrsInput)
        assertEquals(50.4501, result.point.latitude, 1e-4)
        assertEquals(30.5234, result.point.longitude, 1e-4)
        assertEquals("50.45010, 30.52340", result.formattedWgs84)
        assertNotNull(result.formattedMgrs)
    }

    @Test
    fun `parses ukrainian decimal comma pair separated by whitespace`() {
        val result = CoordinateSearchParser.parse("49,8397 24,0297")
        assertNotNull(result)
        assertEquals(49.8397, result!!.point.latitude, 1e-4)
        assertEquals(24.0297, result.point.longitude, 1e-4)
    }

    @Test
    fun `parses mgrs coordinate`() {
        val origin = GeoPoint(50.4501, 30.5234)
        val mgrs = MgrsConverter.formatMgrs(origin)
        val result = CoordinateSearchParser.parse(mgrs)
        assertNotNull(result)
        assertTrue(result!!.isMgrsInput)
        assertEquals(origin.latitude, result.point.latitude, 0.001)
        assertEquals(origin.longitude, result.point.longitude, 0.001)
    }

    @Test
    fun `returns null for text or out of range coordinates`() {
        assertNull(CoordinateSearchParser.parse(""))
        assertNull(CoordinateSearchParser.parse("Кам'янець-Подільський"))
        assertNull(CoordinateSearchParser.parse("99.0, 30.0"))
    }
}
