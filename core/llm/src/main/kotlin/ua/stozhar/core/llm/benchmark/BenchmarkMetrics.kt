package ua.stozhar.core.llm.benchmark

/** Pure-Kotlin metrics calculations shared by the runner, formatter, and JVM tests. */
object BenchmarkMetrics {
    private const val MILLIS_PER_SECOND = 1000.0
    private const val THERMAL_STATUS_NONE = 0
    private const val THERMAL_STATUS_LIGHT = 1
    private const val THERMAL_STATUS_MODERATE = 2
    private const val THERMAL_STATUS_SEVERE = 3
    private const val THERMAL_STATUS_CRITICAL = 4
    private const val THERMAL_STATUS_EMERGENCY = 5
    private const val THERMAL_STATUS_SHUTDOWN = 6

    /** Computes tokens per second, returning 0.0 when duration or token count is non-positive. */
    fun computeTokensPerSecond(
        generatedTokens: Int,
        durationMs: Long,
    ): Double {
        if (generatedTokens <= 0 || durationMs <= 0L) {
            return 0.0
        }
        return generatedTokens / (durationMs / MILLIS_PER_SECOND)
    }

    /** Computes the arithmetic mean of [values], or 0.0 for an empty list. */
    fun computeAverage(values: List<Double>): Double = if (values.isEmpty()) 0.0 else values.average()

    /** Computes the median of [values], or 0.0 for an empty list. */
    fun computeMedian(values: List<Double>): Double {
        if (values.isEmpty()) {
            return 0.0
        }
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[middle]
        } else {
            (sorted[middle - 1] + sorted[middle]) / 2.0
        }
    }

    /** Maps Android `PowerManager.THERMAL_STATUS_*` constants to stable English labels. */
    fun thermalStatusLabel(statusCode: Int): String =
        when (statusCode) {
            THERMAL_STATUS_NONE -> {
                "NONE"
            }

            THERMAL_STATUS_LIGHT -> {
                "LIGHT"
            }

            THERMAL_STATUS_MODERATE -> {
                "MODERATE"
            }

            THERMAL_STATUS_SEVERE -> {
                "SEVERE"
            }

            THERMAL_STATUS_CRITICAL -> {
                "CRITICAL"
            }

            THERMAL_STATUS_EMERGENCY -> {
                "EMERGENCY"
            }

            THERMAL_STATUS_SHUTDOWN -> {
                "SHUTDOWN"
            }

            else -> {
                "UNKNOWN"
            }
        }
}
