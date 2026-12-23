package ua.stozhar.core.device

import org.junit.Assert.assertEquals
import org.junit.Test

class CpuInfoParserTest {
    @Test
    fun `parses arm64 features line`() {
        val cpuInfo =
            """
            processor       : 0
            BogoMIPS        : 38.40
            Features        : fp asimd evtstrm aes pmull sha1 sha2 crc32
            CPU implementer : 0x41
            """.trimIndent()
        assertEquals(
            setOf("fp", "asimd", "evtstrm", "aes", "pmull", "sha1", "sha2", "crc32"),
            CpuInfoParser.parse(cpuInfo),
        )
    }

    @Test
    fun `parses x86 flags line`() {
        val cpuInfo =
            "processor\t: 0\n" +
                "flags\t\t: fpu vme de pse sse4_2 avx2\n" +
                "model name\t: Android virtual processor"
        assertEquals(
            setOf("fpu", "vme", "de", "pse", "sse4_2", "avx2"),
            CpuInfoParser.parse(cpuInfo),
        )
    }

    @Test
    fun `merges features from every core`() {
        val cpuInfo =
            """
            processor : 0
            Features  : fp asimd aes
            processor : 1
            Features  : fp asimd sha2
            """.trimIndent()
        assertEquals(
            setOf("fp", "asimd", "aes", "sha2"),
            CpuInfoParser.parse(cpuInfo),
        )
    }

    @Test
    fun `normalizes feature names and ignores blank tokens`() {
        assertEquals(
            setOf("fp", "asimd"),
            CpuInfoParser.parse("Features :  FP  ASIMD   \n"),
        )
    }

    @Test
    fun `returns empty set when features are absent`() {
        assertEquals(emptySet<String>(), CpuInfoParser.parse("processor : 0\nBogoMIPS : 38.40\n"))
        assertEquals(emptySet<String>(), CpuInfoParser.parse(""))
    }
}
