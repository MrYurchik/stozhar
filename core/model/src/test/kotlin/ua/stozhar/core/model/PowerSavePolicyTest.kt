package ua.stozhar.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerSavePolicyTest {
    @Test
    fun `normal cadence matches the geolocation defaults`() {
        assertEquals(2_000L, PowerSavePolicy.gpsIntervalMillis(false))
        assertEquals(5f, PowerSavePolicy.gpsMinDistanceMeters(false))
        assertEquals(2, PowerSavePolicy.gpsIntervalSeconds(false))
    }

    @Test
    fun `battery saver requests rarer GPS fixes`() {
        val normalInterval = PowerSavePolicy.gpsIntervalMillis(false)
        val powerSaveInterval = PowerSavePolicy.gpsIntervalMillis(true)
        val normalDistance = PowerSavePolicy.gpsMinDistanceMeters(false)
        val powerSaveDistance = PowerSavePolicy.gpsMinDistanceMeters(true)

        assertEquals(10_000L, powerSaveInterval)
        assertEquals(20f, powerSaveDistance)
        assertEquals(10, PowerSavePolicy.gpsIntervalSeconds(true))
        assertTrue("battery saver interval must be longer", powerSaveInterval > normalInterval)
        assertTrue("battery saver distance must be larger", powerSaveDistance > normalDistance)
    }

    @Test
    fun `local AI block message is present`() {
        assertTrue(PowerSavePolicy.LOCAL_AI_DISABLED_MESSAGE.isNotBlank())
    }
}
