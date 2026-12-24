package ua.stozhar.core.ui.power

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerSaveSettingsTest {
    @Test
    fun `defaults to off`() {
        val settings = MutablePowerSaveSettings()

        assertFalse(settings.enabled.value)
    }

    @Test
    fun `toggle publishes the new mode immediately and persists it`() {
        val persisted = mutableListOf<Boolean>()
        val settings = MutablePowerSaveSettings(initialEnabled = false, persist = persisted::add)

        settings.setEnabled(true)

        assertTrue("state must change synchronously", settings.enabled.value)
        assertEquals(listOf(true), persisted)

        settings.setEnabled(false)

        assertFalse(settings.enabled.value)
        assertEquals(listOf(true, false), persisted)
    }

    @Test
    fun `setting the same value does not persist again`() {
        val persisted = mutableListOf<Boolean>()
        val settings = MutablePowerSaveSettings(initialEnabled = true, persist = persisted::add)

        settings.setEnabled(true)
        settings.setEnabled(true)

        assertTrue(settings.enabled.value)
        assertTrue(persisted.isEmpty())
    }

    @Test
    fun `restores the persisted mode on creation`() {
        val settings = MutablePowerSaveSettings(initialEnabled = true)

        assertTrue(settings.enabled.value)
    }

    @Test
    fun `flow emits the toggled value to observers`() {
        val settings = MutablePowerSaveSettings()
        settings.setEnabled(true)

        val observed = runBlocking { settings.enabled.first() }

        assertTrue(observed)
    }
}
