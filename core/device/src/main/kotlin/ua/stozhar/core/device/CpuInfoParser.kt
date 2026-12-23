package ua.stozhar.core.device

import java.util.Locale

/**
 * Extracts CPU feature names from the contents of `/proc/cpuinfo`.
 *
 * ARM kernels expose them on the `Features` line, x86 kernels on `flags`.
 * Heterogeneous (big.LITTLE) devices publish one block per core, so features
 * from every core are merged. Names are normalized to lowercase.
 */
object CpuInfoParser {
    const val PROC_CPUINFO_PATH: String = "/proc/cpuinfo"

    private val featureKeys = setOf("features", "flags", "cpu features")
    private val whitespace = Regex("\\s+")

    fun parse(cpuInfo: String): Set<String> {
        val features = LinkedHashSet<String>()
        cpuInfo
            .lineSequence()
            .flatMap { featureTokens(it).asSequence() }
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .toCollection(features)
        return features
    }

    private fun featureTokens(line: String): List<String> {
        val separator = line.indexOf(':')
        val key = if (separator > 0) line.substring(0, separator).trim().lowercase(Locale.ROOT) else ""
        return if (key in featureKeys) {
            line.substring(separator + 1).trim().split(whitespace)
        } else {
            emptyList()
        }
    }
}
