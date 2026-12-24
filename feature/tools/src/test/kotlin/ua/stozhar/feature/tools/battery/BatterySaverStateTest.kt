package ua.stozhar.feature.tools.battery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatterySaverStateTest {
    @Test
    fun `off keeps the normal cadence animations and local AI`() {
        val state = BatterySaverUiState(isEnabled = false)

        assertEquals(2, state.gpsIntervalSeconds)
        assertTrue(state.animationsEnabled)
        assertTrue(state.localAiEnabled)
    }

    @Test
    fun `on lowers GPS frequency disables animations and turns local AI off`() {
        val state = BatterySaverUiState(isEnabled = true)

        assertEquals(10, state.gpsIntervalSeconds)
        assertFalse(state.animationsEnabled)
        assertFalse(state.localAiEnabled)
    }

    @Test
    fun `effects follow the toggle value directly`() {
        val enabled = BatterySaverUiState(isEnabled = true)
        val disabled = BatterySaverUiState(isEnabled = false)

        assertTrue(enabled.gpsIntervalSeconds > disabled.gpsIntervalSeconds)
        assertFalse(enabled.animationsEnabled)
        assertTrue(disabled.animationsEnabled)
        assertFalse(enabled.localAiEnabled)
        assertTrue(disabled.localAiEnabled)
    }
}
