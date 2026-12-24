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
        assertNull(spec.validator)
        assertEquals(900_000_000L, spec.expectedSizeBytes)
    }

    @Test
    fun `toDownloadSpec validates HTTP If-Range validators`() {
        fun infoWithVersion(version: String) =
            PackUpdateInfo(
                packId = "map-ukraine",
                sourceId = "mapsforge-map-ukraine",
                status = PackUpdateStatus.UPDATE_AVAILABLE,
                availableVersionValue = version,
                resolvedUrl = "https://example.org/pack.bin",
                resolvedFileName = "pack.bin",
                checkedAt = 1L,
            )

        // Strong quoted ETag is forwarded verbatim.
        assertEquals("\"etag-v2\"", infoWithVersion("\"etag-v2\"").toDownloadSpec()!!.validator)
        // Unquoted ETag from normalized source token is dropped.
        assertNull(infoWithVersion("etag-v2").toDownloadSpec()!!.validator)
        // Weak ETag is invalid for If-Range (RFC 9110 §13.1.5).
        assertNull(infoWithVersion("W/\"etag-v2\"").toDownloadSpec()!!.validator)
        // Valid RFC 1123 HTTP date is forwarded verbatim.
        val rfc1123 = "Wed, 23 Dec 2026 12:00:00 GMT"
        assertEquals(rfc1123, infoWithVersion(rfc1123).toDownloadSpec()!!.validator)
        // Non-HTTP source tokens (Kiwix filename, HF commit SHA, Overpass ISO timestamp) yield null.
        assertNull(infoWithVersion("wikipedia_uk_all_maxi_2026-12.zim").toDownloadSpec()!!.validator)
        assertNull(infoWithVersion("0123456789abcdef0123456789abcdef01234567").toDownloadSpec()!!.validator)
        assertNull(infoWithVersion("2026-12-23T12:00:00Z").toDownloadSpec()!!.validator)
        // Explicit validator override is validated identically.
        assertEquals("\"raw-v3\"", infoWithVersion("etag-v2").toDownloadSpec(validator = "\"raw-v3\"")!!.validator)
        assertNull(infoWithVersion("\"etag-v2\"").toDownloadSpec(validator = "unquoted")!!.validator)
    }

    @Test
    fun `statusStringResId maps every status to its Ukrainian string resource`() {
        assertEquals(
            R.string.update_status_available,
            UpdateCheckFormatter.statusStringResId(PackUpdateStatus.UPDATE_AVAILABLE),
        )
        assertEquals(
            R.string.update_status_up_to_date,
            UpdateCheckFormatter.statusStringResId(PackUpdateStatus.UP_TO_DATE),
        )
        assertEquals(
            R.string.update_status_failed,
            UpdateCheckFormatter.statusStringResId(PackUpdateStatus.FAILED),
        )
    }

    @Test
    fun `formatMetaParts handles date, size, both and neither`() {
        val published = Instant.parse("2026-12-23T12:00:00Z")
        val base =
            PackUpdateInfo(
                packId = "map-ukraine",
                sourceId = "mapsforge-map-ukraine",
                status = PackUpdateStatus.UPDATE_AVAILABLE,
                checkedAt = 1L,
            )
        val combine: (String, String) -> String = { date, size -> "$date · $size" }
        val sizeFmt: (Long) -> String = { bytes -> UpdateCheckFormatter.formatSizeBytes(bytes) }

        assertNull(UpdateCheckFormatter.formatMetaParts(base, ZoneOffset.UTC, sizeFmt, combine))
        assertEquals(
            "23.12.2026",
            UpdateCheckFormatter.formatMetaParts(
                base.copy(availablePublishedAt = published),
                ZoneOffset.UTC,
                sizeFmt,
                combine,
            ),
        )
        assertEquals(
            "2.0 KB",
            UpdateCheckFormatter.formatMetaParts(
                base.copy(availableSizeBytes = 2_048L),
                ZoneOffset.UTC,
                sizeFmt,
                combine,
            ),
        )
        assertEquals(
            "23.12.2026 · 2.0 KB",
            UpdateCheckFormatter.formatMetaParts(
                base.copy(availablePublishedAt = published, availableSizeBytes = 2_048L),
                ZoneOffset.UTC,
                sizeFmt,
                combine,
            ),
        )
    }
}
