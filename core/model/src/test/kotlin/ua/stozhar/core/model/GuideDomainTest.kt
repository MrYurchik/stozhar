package ua.stozhar.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GuideDomainTest {
    @Test
    fun `exposes stable metadata keys`() {
        assertEquals(listOf("medicine", "survival", "safety", "general"), GuideDomain.entries.map { it.key })
    }

    @Test
    fun `resolves keys case-insensitively and trims input`() {
        assertEquals(GuideDomain.MEDICINE, GuideDomain.fromKey("medicine"))
        assertEquals(GuideDomain.SURVIVAL, GuideDomain.fromKey(" SURVIVAL "))
        assertEquals(GuideDomain.SAFETY, GuideDomain.fromKey("Safety"))
        assertEquals(GuideDomain.GENERAL, GuideDomain.fromKey("general"))
    }

    @Test
    fun `returns null for unknown domain keys`() {
        assertNull(GuideDomain.fromKey("unknown"))
        assertNull(GuideDomain.fromKey(""))
    }
}
