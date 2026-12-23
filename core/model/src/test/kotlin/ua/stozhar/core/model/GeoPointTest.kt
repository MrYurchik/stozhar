package ua.stozhar.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoPointTest {
    @Test
    fun `accepts valid coordinates including extremes`() {
        val kyiv = GeoPoint(50.4501, 30.5234)
        assertEquals(50.4501, kyiv.latitude, 0.0)
        assertEquals(30.5234, kyiv.longitude, 0.0)

        assertNotNull(GeoPoint.ofOrNull(90.0, 180.0))
        assertNotNull(GeoPoint.ofOrNull(-90.0, -180.0))
    }

    @Test
    fun `rejects out of range coordinates`() {
        assertThrows(IllegalArgumentException::class.java) { GeoPoint(90.1, 30.0) }
        assertThrows(IllegalArgumentException::class.java) { GeoPoint(-90.1, 30.0) }
        assertThrows(IllegalArgumentException::class.java) { GeoPoint(50.0, 180.1) }
        assertThrows(IllegalArgumentException::class.java) { GeoPoint(50.0, -180.1) }
    }

    @Test
    fun `rejects non-finite coordinates`() {
        assertFalse(GeoPoint.isValidLatitude(Double.NaN))
        assertFalse(GeoPoint.isValidLongitude(Double.POSITIVE_INFINITY))
        assertThrows(IllegalArgumentException::class.java) { GeoPoint(Double.NaN, 30.0) }
        assertThrows(IllegalArgumentException::class.java) { GeoPoint(50.0, Double.NEGATIVE_INFINITY) }
        assertNull(GeoPoint.ofOrNull(Double.NaN, 30.0))
    }

    @Test
    fun `ofOrNull returns null instead of throwing for invalid input`() {
        assertNull(GeoPoint.ofOrNull(91.0, 30.0))
        assertNull(GeoPoint.ofOrNull(50.0, 181.0))
        assertTrue(GeoPoint.isValidLatitude(50.4501))
        assertTrue(GeoPoint.isValidLongitude(30.5234))
    }
}
