package ua.stozhar.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class UpdateCheckFormatterAndPolicyTest {
    @Test
    fun `default policy disables auto download and checks daily on wifi`() {
        val policy = UpdateCheckPolicy()
        assertFalse(policy.autoDownloadEnabled)
        assertEquals(24L, policy.periodicIntervalHours)
        assertTrue(policy.wifiOnlyForPeriodic)
        assertFalse(policy.checkUninstalledPacks)
    }

    @Test
    fun `policy rejects zero or negative interval`() {
        assertThrows(IllegalArgumentException::class.java) {
            UpdateCheckPolicy(periodicIntervalHours = 0L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            UpdateCheckPolicy(periodicIntervalHours = -5L)
        }
    }

    @Test
    fun `formatDate uses dd MM yyyy in the requested zone`() {
        val date = Instant.parse("2026-12-23T23:30:00Z")
        assertEquals("23.12.2026", UpdateCheckFormatter.formatDate(date, ZoneOffset.UTC))
        assertEquals("24.12.2026", UpdateCheckFormatter.formatDate(date, ZoneOffset.ofHours(2)))
    }

    @Test
    fun `formatSizeBytes scales across units`() {
        assertEquals("512 B", UpdateCheckFormatter.formatSizeBytes(512L))
        assertEquals("2.0 KB", UpdateCheckFormatter.formatSizeBytes(2_048L))
        assertEquals("858.3 MB", UpdateCheckFormatter.formatSizeBytes(900_000_000L))
        assertEquals("1.7 GB", UpdateCheckFormatter.formatSizeBytes(1_834_426_016L))
    }

    @Test
    fun `toDownloadSpec returns null when required fields are missing`() {
        val incomplete =
            PackUpdateInfo(
                packId = "map-ukraine",
                sourceId = "mapsforge-map-ukraine",
                status = PackUpdateStatus.UPDATE_AVAILABLE,
                availableVersionValue = "etag-2",
                checkedAt = 1L,
            )
        assertNull(incomplete.toDownloadSpec())

        val complete =
            incomplete.copy(
                resolvedUrl = "https://example.org/ukraine.map",
                resolvedFileName = "ukraine.map",
                availableSizeBytes = 900_000_000L,
            )
        val spec = complete.toDownloadSpec()
        assertNotNull(spec)
        assertEquals("map-ukraine", spec!!.packId)
        assertEquals("etag-2", spec.versionValue)
        assertEquals(900_000_000L, spec.expectedSizeBytes)
    }
}
