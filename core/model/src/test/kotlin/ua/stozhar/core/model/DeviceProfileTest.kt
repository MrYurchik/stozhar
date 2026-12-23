package ua.stozhar.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DeviceProfileTest {
    private val gib = 1024L * 1024L * 1024L

    private fun profile(
        totalRamGb: Long,
        availableRamGb: Long = totalRamGb / 2,
    ) = DeviceProfile(
        totalRamBytes = totalRamGb * gib,
        availableRamBytes = availableRamGb * gib,
        abi = Abi.ARM64_V8A,
        cpuFeatures = setOf("neon", "asimd"),
        freeStorageBytes = 8L * gib,
        totalStorageBytes = 64L * gib,
        androidSdkInt = 37,
        androidRelease = "17",
    )

    @Test
    fun `covers common ram capacities`() {
        val capacitiesGb = listOf(3L, 4L, 6L, 8L, 12L)
        val totals = capacitiesGb.map { profile(it).totalRamBytes }
        assertEquals(capacitiesGb.map { it * gib }, totals)
    }

    @Test
    fun `accepts optional fields as absent`() {
        val minimal =
            DeviceProfile(
                totalRamBytes = 4L * gib,
                availableRamBytes = 4L * gib,
                abi = Abi.X86_64,
                freeStorageBytes = 0L,
                androidSdkInt = 28,
            )
        assertEquals(Abi.X86_64, minimal.abi)
        assertEquals(emptySet<String>(), minimal.cpuFeatures)
        assertEquals(null, minimal.totalStorageBytes)
    }

    @Test
    fun `rejects inconsistent measurements`() {
        assertThrows(IllegalArgumentException::class.java) {
            DeviceProfile(0L, 0L, Abi.ARM64_V8A, freeStorageBytes = 1L, androidSdkInt = 37)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceProfile(4L * gib, 5L * gib, Abi.ARM64_V8A, freeStorageBytes = 1L, androidSdkInt = 37)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceProfile(4L * gib, 1L * gib, Abi.ARM64_V8A, freeStorageBytes = -1L, androidSdkInt = 37)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceProfile(
                totalRamBytes = 4L * gib,
                availableRamBytes = 1L * gib,
                abi = Abi.ARM64_V8A,
                freeStorageBytes = 10L,
                totalStorageBytes = 5L,
                androidSdkInt = 37,
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceProfile(4L * gib, 1L * gib, Abi.ARM64_V8A, freeStorageBytes = 1L, androidSdkInt = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceProfile(
                totalRamBytes = 4L * gib,
                availableRamBytes = 1L * gib,
                abi = Abi.ARM64_V8A,
                cpuFeatures = setOf(" "),
                freeStorageBytes = 1L,
                androidSdkInt = 37,
            )
        }
    }

    @Test
    fun `resolves android abi names`() {
        assertEquals(Abi.ARM64_V8A, Abi.fromAndroidName("arm64-v8a"))
        assertEquals(Abi.ARMEABI_V7A, Abi.fromAndroidName("armeabi-v7a"))
        assertEquals(Abi.X86_64, Abi.fromAndroidName("x86_64"))
        assertEquals(Abi.X86, Abi.fromAndroidName("x86"))
        assertEquals(Abi.ARM64_V8A, Abi.fromAndroidName(" ARM64-V8A "))
        assertEquals(Abi.UNKNOWN, Abi.fromAndroidName("mips"))
        assertEquals("arm64-v8a", Abi.ARM64_V8A.androidName)
    }
}
