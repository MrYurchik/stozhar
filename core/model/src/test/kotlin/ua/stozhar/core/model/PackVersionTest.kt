package ua.stozhar.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class PackVersionTest {
    private val sha = "a".repeat(64)

    @Test
    fun `accepts a full version descriptor`() {
        val version =
            PackVersion(
                value = "etag-123",
                publishedAt = Instant.parse("2026-12-01T10:00:00Z"),
                sizeBytes = 1024L,
                sha256 = sha,
            )
        assertEquals("etag-123", version.value)
        assertEquals(1024L, version.sizeBytes)
        assertEquals(sha, version.sha256)
    }

    @Test
    fun `accepts optional fields and uppercase checksum`() {
        val version = PackVersion(value = "2026-12-01", sha256 = "AB".repeat(32))
        assertEquals("2026-12-01", version.value)
        assertEquals("AB".repeat(32), version.sha256)
    }

    @Test
    fun `rejects blank value negative size and malformed checksum`() {
        assertThrows(IllegalArgumentException::class.java) { PackVersion(value = "  ") }
        assertThrows(IllegalArgumentException::class.java) { PackVersion(value = "v1", sizeBytes = -1L) }
        assertThrows(IllegalArgumentException::class.java) { PackVersion(value = "v1", sha256 = "abc") }
        assertThrows(IllegalArgumentException::class.java) { PackVersion(value = "v1", sha256 = "z".repeat(64)) }
    }

    @Test
    fun `differsFrom compares version identity`() {
        val first = PackVersion(value = "etag-1")
        val same = PackVersion(value = "etag-1", sizeBytes = 100L)
        val next = PackVersion(value = "etag-2")

        assertFalse(first.differsFrom(same))
        assertTrue(first.differsFrom(next))
    }
}
