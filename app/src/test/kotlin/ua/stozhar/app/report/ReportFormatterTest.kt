package ua.stozhar.app.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportFormatterTest {
    private val baseSnapshot =
        ReportSnapshot(
            generatedAt = "2026-12-23T18:30:00Z",
            appVersionName = "0.1.0",
            appVersionCode = 7L,
            deviceManufacturer = "Google",
            deviceModel = "Pixel 7",
            androidRelease = "17",
            androidSdk = 37,
            logs =
                listOf(
                    "2026-12-23T18:29:00Z I/Stozhar: app started",
                    "2026-12-23T18:29:30Z I/Stozhar: report export started",
                ),
        )

    @Test
    fun formatContainsVersionDeviceAndLogs() {
        val report = ReportFormatter.format(baseSnapshot)

        assertEquals(
            listOf(
                "Stozhar diagnostic report",
                "Generated: 2026-12-23T18:30:00Z",
                "App version: 0.1.0 (7)",
                "Device model: Google Pixel 7",
                "Android: 17 (API 37)",
            ),
            report.lineSequence().takeWhile { it.isNotEmpty() }.toList(),
        )
        assertTrue(report.contains("Logs (last 2 lines):"))
        assertTrue(report.contains("app started"))
        assertTrue(report.contains("report export started"))
    }

    @Test
    fun formatHeaderHasOnlyAllowListedFields() {
        val report = ReportFormatter.format(baseSnapshot)
        val headerLines = report.lineSequence().takeWhile { it.isNotEmpty() }.toList()

        val allowedPrefixes =
            listOf(
                "Stozhar diagnostic report",
                "Generated: ",
                "App version: ",
                "Device model: ",
                "Android: ",
            )
        headerLines.forEach { line ->
            assertTrue(
                "Unexpected header line: $line",
                allowedPrefixes.any { prefix -> line.startsWith(prefix) },
            )
        }
        assertFalse(report.contains("bookmark", ignoreCase = true))
        assertFalse(report.contains("chat", ignoreCase = true))
    }

    @Test
    fun formatRedactsCoordinatesInLogs() {
        val snapshot =
            baseSnapshot.copy(
                logs =
                    listOf(
                        "position lat=50.4501 lon=30.5234",
                        "geo:50.4501,30.5234",
                        "50.4501, 30.5234",
                    ),
            )

        val report = ReportFormatter.format(snapshot)

        assertFalse(report.contains("50.4501"))
        assertFalse(report.contains("30.5234"))
        assertTrue(report.contains("<redacted>"))
        assertTrue(report.contains("<redacted-coordinates>"))
    }

    @Test
    fun formatHandlesEmptyLogs() {
        val report = ReportFormatter.format(baseSnapshot.copy(logs = emptyList()))

        assertTrue(report.contains("Logs (last 0 lines):"))
        assertTrue(report.contains("(no log entries)"))
    }

    @Test
    fun formatUsesUnknownWhenDeviceModelIsBlank() {
        val report =
            ReportFormatter.format(
                baseSnapshot.copy(deviceManufacturer = "", deviceModel = ""),
            )

        assertTrue(report.contains("Device model: unknown"))
    }
}
