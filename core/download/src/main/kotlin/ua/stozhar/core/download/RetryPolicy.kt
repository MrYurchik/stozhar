package ua.stozhar.core.download

/**
 * Retry policy of the download engine.
 *
 * A single engine run makes up to [maxAttempts] attempts. Between attempts it
 * waits [initialDelayMs] multiplied by [backoffFactor] for each previous
 * failure, capped at [maxDelayMs]. Sleeping is injectable in
 * [DownloadEngine] so tests never wait for real time.
 */
data class RetryPolicy(
    val maxAttempts: Int = DEFAULT_MAX_ATTEMPTS,
    val initialDelayMs: Long = DEFAULT_INITIAL_DELAY_MS,
    val backoffFactor: Double = DEFAULT_BACKOFF_FACTOR,
    val maxDelayMs: Long = DEFAULT_MAX_DELAY_MS,
) {
    init {
        require(maxAttempts >= 1) { "Retry policy needs at least one attempt" }
        require(initialDelayMs >= 0) { "Initial delay must not be negative" }
        require(backoffFactor >= 1.0) { "Backoff factor must be at least 1.0" }
        require(maxDelayMs >= initialDelayMs) { "Max delay must not be less than the initial delay" }
    }

    /**
     * Delay before the next attempt after [failedAttempt] attempts failed
     * (1-based). The first retry waits [initialDelayMs].
     */
    fun delayAfter(failedAttempt: Int): Long {
        require(failedAttempt >= 1) { "Failed attempt index is 1-based" }
        var delay = initialDelayMs.toDouble()
        repeat(failedAttempt - 1) { delay *= backoffFactor }
        return delay.toLong().coerceAtMost(maxDelayMs)
    }

    companion object {
        const val DEFAULT_MAX_ATTEMPTS: Int = 3
        const val DEFAULT_INITIAL_DELAY_MS: Long = 1_000L
        const val DEFAULT_BACKOFF_FACTOR: Double = 2.0
        const val DEFAULT_MAX_DELAY_MS: Long = 30_000L
    }
}
