package ua.stozhar.app.report

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class RollingLogFileTest {
    private val tempDir: File = Files.createTempDirectory("stozhar-log-test").toFile()
    private val logFile = File(tempDir, "logs/stozhar.log")
    private val clock = Clock.fixed(Instant.parse("2026-12-23T18:00:00Z"), ZoneOffset.UTC)

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun appendWritesTimestampedSanitizedLine() {
        val log = RollingLogFile(logFile, clock)

        log.append("I", "Stozhar", "app started\nlat=50.4501")

        assertEquals(
            listOf("2026-12-23T18:00:00Z I/Stozhar: app started lat=<redacted>"),
            log.tail(),
        )
    }

    @Test
    fun appendKeepsOnlyNewestLines() {
        val log = RollingLogFile(logFile, clock, maxLines = 3)

        (1..5).forEach { index -> log.append("I", "Stozhar", "message $index") }

        val lines = log.tail(10)
        assertEquals(3, lines.size)
        assertTrue(lines[0].endsWith("message 3"))
        assertTrue(lines[1].endsWith("message 4"))
        assertTrue(lines[2].endsWith("message 5"))
    }

    @Test
    fun tailHonoursLimit() {
        val log = RollingLogFile(logFile, clock)
        (1..4).forEach { index -> log.append("I", "Stozhar", "message $index") }

        val lines = log.tail(2)

        assertEquals(2, lines.size)
        assertTrue(lines[0].endsWith("message 3"))
        assertTrue(lines[1].endsWith("message 4"))
    }

    @Test
    fun tailReturnsEmptyForMissingFile() {
        val log = RollingLogFile(File(tempDir, "missing.log"), clock)

        assertEquals(emptyList<String>(), log.tail())
    }

    @Test
    fun appendTruncatesLongMessages() {
        val log = RollingLogFile(logFile, clock)

        log.append("I", "Stozhar", "x".repeat(900))

        val line = log.tail().single()
        val message = line.substringAfter("I/Stozhar: ")
        assertEquals(RollingLogFile.MAX_MESSAGE_LENGTH, message.length)
        assertFalse(message.length > RollingLogFile.MAX_MESSAGE_LENGTH)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonPositiveMaxLines() {
        RollingLogFile(logFile, clock, maxLines = 0)
    }
}
