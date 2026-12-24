package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsUpdateIntervalTest {
    @Test
    fun `normal mode keeps the 2 second 5 meter cadence`() {
        val interval = PositionDefaults.updateInterval(powerSaveEnabled = false)

        assertEquals(2_000L, interval.minTimeMillis)
        assertEquals(5f, interval.minDistanceMeters)
        assertEquals(PositionDefaults.MIN_UPDATE_TIME_MS, interval.minTimeMillis)
        assertEquals(PositionDefaults.MIN_UPDATE_DISTANCE_METERS, interval.minDistanceMeters)
    }

    @Test
    fun `battery saver lowers the GPS frequency`() {
        val normal = PositionDefaults.updateInterval(powerSaveEnabled = false)
        val saver = PositionDefaults.updateInterval(powerSaveEnabled = true)

        assertEquals(10_000L, saver.minTimeMillis)
        assertEquals(20f, saver.minDistanceMeters)
        assertTrue("battery saver must ask for less frequent fixes", saver.minTimeMillis > normal.minTimeMillis)
        assertTrue("battery saver must ask for larger moves", saver.minDistanceMeters > normal.minDistanceMeters)
        assertNotEquals(normal, saver)
    }
}
