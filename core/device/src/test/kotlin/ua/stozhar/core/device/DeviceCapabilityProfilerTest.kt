package ua.stozhar.core.device

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import ua.stozhar.core.model.Abi
import ua.stozhar.core.model.DeviceProfile

class DeviceCapabilityProfilerTest {
    private val gib = 1024L * 1024L * 1024L

    private fun readings(
        totalRamGb: Long,
        availableRamGb: Long,
    ) = DeviceReadings(
        totalRamBytes = totalRamGb * gib,
        availableRamBytes = availableRamGb * gib,
        supportedAbis = listOf("arm64-v8a", "armeabi-v7a"),
        cpuFeatures = setOf("fp", "asimd", "aes"),
        freeStorageBytes = 12L * gib,
        totalStorageBytes = 64L * gib,
        androidSdkInt = 34,
        androidRelease = "14",
    )

    private fun DeviceReadings.profile(): DeviceProfile =
        runBlocking {
            DeviceCapabilityProfiler(DeviceProbe { this@profile }).profile()
        }

    private fun abiOf(vararg abis: String): Abi = readings(8, 4).copy(supportedAbis = abis.toList()).profile().abi

    @Test
    fun `profiles 3 4 6 8 and 12 gb ram devices`() {
        val availableByCapacityGb = linkedMapOf(3L to 1L, 4L to 2L, 6L to 3L, 8L to 4L, 12L to 6L)
        for ((capacityGb, availableGb) in availableByCapacityGb) {
            val profile = readings(totalRamGb = capacityGb, availableRamGb = availableGb).profile()
            assertEquals(capacityGb * gib, profile.totalRamBytes)
            assertEquals(availableGb * gib, profile.availableRamBytes)
            assertEquals(Abi.ARM64_V8A, profile.abi)
            assertEquals(setOf("fp", "asimd", "aes"), profile.cpuFeatures)
            assertEquals(12L * gib, profile.freeStorageBytes)
            assertEquals(64L * gib, profile.totalStorageBytes)
            assertEquals(34, profile.androidSdkInt)
            assertEquals("14", profile.androidRelease)
        }
    }

    @Test
    fun `resolves primary abi from supported list`() {
        assertEquals(Abi.ARM64_V8A, abiOf("arm64-v8a", "armeabi-v7a"))
        assertEquals(Abi.X86_64, abiOf("x86_64", "x86"))
        assertEquals(Abi.X86_64, abiOf("mips", "x86_64"))
        assertEquals(Abi.UNKNOWN, abiOf("mips"))
        assertEquals(Abi.UNKNOWN, abiOf())
    }

    @Test
    fun `normalizes inconsistent platform readings`() {
        val profile =
            DeviceReadings(
                totalRamBytes = 4L * gib,
                availableRamBytes = 9L * gib,
                supportedAbis = listOf("arm64-v8a"),
                cpuFeatures = setOf(" NEON ", "", "  ", "AES"),
                freeStorageBytes = -10L,
                totalStorageBytes = -1L,
                androidSdkInt = 28,
                androidRelease = "  ",
            ).profile()
        assertEquals(4L * gib, profile.totalRamBytes)
        assertEquals(4L * gib, profile.availableRamBytes)
        assertEquals(setOf("neon", "aes"), profile.cpuFeatures)
        assertEquals(0L, profile.freeStorageBytes)
        assertNull(profile.totalStorageBytes)
        assertNull(profile.androidRelease)
    }

    @Test
    fun `drops total storage smaller than free storage`() {
        val profile =
            readings(8, 4)
                .copy(freeStorageBytes = 20L * gib, totalStorageBytes = 10L * gib)
                .profile()
        assertEquals(20L * gib, profile.freeStorageBytes)
        assertNull(profile.totalStorageBytes)
    }

    @Test
    fun `keeps absent optional values`() {
        val profile =
            readings(4, 2)
                .copy(totalStorageBytes = null, androidRelease = null, cpuFeatures = emptySet())
                .profile()
        assertNull(profile.totalStorageBytes)
        assertNull(profile.androidRelease)
        assertEquals(emptySet<String>(), profile.cpuFeatures)
    }

    @Test
    fun `rejects devices with non positive total ram`() {
        assertThrows(IllegalArgumentException::class.java) {
            readings(totalRamGb = 0, availableRamGb = 0).profile()
        }
    }

    @Test
    fun `rejects invalid android sdk level`() {
        assertThrows(IllegalArgumentException::class.java) {
            readings(4, 2).copy(androidSdkInt = 0).profile()
        }
    }
}
