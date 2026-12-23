package ua.stozhar.app.report

import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Instant

/**
 * Bounded app-owned log file. It stores only messages passed to [append] and
 * runs every message through [SensitiveDataFilter] before writing.
 */
class RollingLogFile(
    private val file: File,
    private val clock: Clock = Clock.systemUTC(),
    private val maxLines: Int = DEFAULT_MAX_LINES,
) {
    init {
        require(maxLines > 0) { "maxLines must be positive" }
    }

    @Synchronized
    @Throws(IOException::class)
    fun append(
        level: String,
        tag: String,
        message: String,
    ) {
        val singleLine = SensitiveDataFilter.redact(message).take(MAX_MESSAGE_LENGTH)
        val line = "${Instant.now(clock)} $level/$tag: $singleLine"
        file.parentFile?.mkdirs()
        file.appendText(line + "\n", Charsets.UTF_8)
        val lines = file.readLines(Charsets.UTF_8)
        if (lines.size > maxLines) {
            val kept = lines.takeLast(maxLines)
            file.writeText(kept.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
        }
    }

    @Synchronized
    @Throws(IOException::class)
    fun tail(limit: Int = DEFAULT_TAIL_LINES): List<String> {
        if (!file.isFile || limit <= 0) return emptyList()
        return file
            .readLines(Charsets.UTF_8)
            .filter { it.isNotBlank() }
            .takeLast(limit)
    }

    companion object {
        const val DEFAULT_MAX_LINES = 400
        const val DEFAULT_TAIL_LINES = 200
        const val MAX_MESSAGE_LENGTH = 500
    }
}
