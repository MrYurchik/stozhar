package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.ShelterSourcePriority

class ShelterSourceRegistryTest {
    @Test
    fun allowlistContainsExactlyApprovedCp3VariantASources() {
        val ids = ShelterSourceRegistry.approvedSources.map { it.id }.toSet()
        assertEquals(
            setOf(
                ShelterSourceRegistry.ID_KYIV_SHELTERS,
                ShelterSourceRegistry.ID_KYIV_INVINCIBILITY,
                ShelterSourceRegistry.ID_LVIV_PROTECTIVE,
                ShelterSourceRegistry.ID_LVIV_SIMPLE,
                ShelterSourceRegistry.ID_LVIV_DUAL_USE,
                ShelterSourceRegistry.ID_CHERNIVTSI_INVINCIBILITY,
                ShelterSourceRegistry.ID_ZAKARPATTIA_SHELTERS,
                ShelterSourceRegistry.ID_MININFRA_BARRIER_FREE,
            ),
            ids,
        )
    }

    @Test
    fun excludedSourcesAreRejected() {
        assertFalse(ShelterSourceRegistry.isApproved("osm-amenity-shelter"))
        assertFalse(ShelterSourceRegistry.isApproved("dsns-official-api"))
        assertFalse(ShelterSourceRegistry.isApproved("nezlamnist-bot"))
        assertNull(ShelterSourceRegistry.findById("osm-shelter"))
    }

    @Test
    fun allApprovedSourcesUseHttpsAndCcByLicense() {
        ShelterSourceRegistry.approvedSources.forEach { source ->
            assertTrue("${source.id} pageUrl must be HTTPS", source.pageUrl.startsWith("https://"))
            assertTrue("${source.id} downloadUrl must be HTTPS", source.downloadUrl.startsWith("https://"))
            assertTrue("${source.id} must be CC BY", source.license.startsWith("CC BY"))
            assertFalse("${source.id} must not point to DSNS", "dsns.gov.ua" in source.downloadUrl)
            assertFalse("${source.id} must not scrape nezlamnist", "nezlamnist.gov.ua" in source.downloadUrl)
        }
    }

    @Test
    fun flagsAndPrioritiesMatchCp3Decision() {
        val zakarpattia = ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_ZAKARPATTIA_SHELTERS)
        assertNotNull(zakarpattia)
        assertTrue(zakarpattia!!.isStale)
        assertEquals(ShelterSourcePriority.MUNICIPAL, zakarpattia.priority)

        val ministry = ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_MININFRA_BARRIER_FREE)
        assertNotNull(ministry)
        assertTrue(ministry!!.isMonitoringSnapshot)
        assertFalse(ministry.isEnabledByDefault)
        assertEquals(ShelterSourcePriority.MINISTRY_MONITORING, ministry.priority)

        val lvivSimple = ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_LVIV_SIMPLE)
        assertNotNull(lvivSimple)
        assertTrue(lvivSimple!!.requiresBrowserUserAgent)
        assertTrue(lvivSimple.isEnabledByDefault)

        val lvivDual = ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_LVIV_DUAL_USE)
        assertNotNull(lvivDual)
        assertTrue(lvivDual!!.downloadUrl.endsWith(".csv"))

        val chernivtsi = ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_CHERNIVTSI_INVINCIBILITY)
        assertNotNull(chernivtsi)
        assertTrue(chernivtsi!!.downloadUrl.endsWith(".json"))

        assertTrue(zakarpattia.downloadUrl.endsWith(".geojson"))
        assertFalse("package_show" in zakarpattia.downloadUrl)
    }
}
