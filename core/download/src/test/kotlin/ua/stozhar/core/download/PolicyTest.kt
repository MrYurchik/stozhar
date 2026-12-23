package ua.stozhar.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class PolicyTest {
    @Test
    fun `wifi-only allows only wifi`() {
        assertNull(NetworkGate.blockReason(NetworkStatus.WIFI, wifiOnly = true))
        assertEquals(NetworkBlockReason.WIFI_REQUIRED, NetworkGate.blockReason(NetworkStatus.CELLULAR, wifiOnly = true))
        assertEquals(NetworkBlockReason.NO_NETWORK, NetworkGate.blockReason(NetworkStatus.NONE, wifiOnly = true))
    }

    @Test
    fun `any network is allowed when wifi-only is off`() {
        assertNull(NetworkGate.blockReason(NetworkStatus.WIFI, wifiOnly = false))
        assertNull(NetworkGate.blockReason(NetworkStatus.CELLULAR, wifiOnly = false))
        assertEquals(NetworkBlockReason.NO_NETWORK, NetworkGate.blockReason(NetworkStatus.NONE, wifiOnly = false))
    }

    @Test
    fun `block reasons map to stable error codes`() {
        assertEquals("no_network", NetworkBlockReason.NO_NETWORK.code)
        assertEquals("wifi_required", NetworkBlockReason.WIFI_REQUIRED.code)
    }

    @Test
    fun `retry delays grow exponentially and are capped`() {
        val policy = RetryPolicy(maxAttempts = 5, initialDelayMs = 1_000L, backoffFactor = 2.0, maxDelayMs = 5_000L)

        assertEquals(1_000L, policy.delayAfter(1))
        assertEquals(2_000L, policy.delayAfter(2))
        assertEquals(4_000L, policy.delayAfter(3))
        assertEquals(5_000L, policy.delayAfter(4))
        assertEquals(5_000L, policy.delayAfter(10))
    }

    @Test
    fun `retry policy rejects invalid configuration`() {
        assertThrows(IllegalArgumentException::class.java) { RetryPolicy(maxAttempts = 0) }
        assertThrows(IllegalArgumentException::class.java) { RetryPolicy(initialDelayMs = -1L) }
        assertThrows(IllegalArgumentException::class.java) { RetryPolicy(backoffFactor = 0.5) }
        assertThrows(IllegalArgumentException::class.java) { RetryPolicy(initialDelayMs = 10L, maxDelayMs = 5L) }
    }

    @Test
    fun `record progress fraction tolerates unknown and zero totals`() {
        val unknown =
            DownloadRecord(
                packId = "p",
                sourceId = "s",
                url = "https://example.org/f",
                fileName = "f",
                versionValue = "v",
            )
        assertNull(unknown.progressFraction)

        val half = unknown.copy(totalBytes = 200L, downloadedBytes = 100L)
        assertEquals(0.5f, half.progressFraction)

        val zeroTotal = unknown.copy(totalBytes = 0L, downloadedBytes = 0L)
        assertNull(zeroTotal.progressFraction)
    }
}
