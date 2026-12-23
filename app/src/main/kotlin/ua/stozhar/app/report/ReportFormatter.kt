package ua.stozhar.app.report

/**
 * Renders a [ReportSnapshot] into the plain-text report saved by the app.
 *
 * The layout is fixed: the header contains only version and device fields from
 * the allow-list, and the rest of the file is the app's own log tail.
 */
object ReportFormatter {
    private const val NO_LOG_ENTRIES = "(no log entries)"

    fun format(snapshot: ReportSnapshot): String =
        buildString {
            appendLine(HEADER)
            appendLine("Generated: ${SensitiveDataFilter.redact(snapshot.generatedAt)}")
            val appVersion = SensitiveDataFilter.redact(snapshot.appVersionName)
            appendLine("App version: $appVersion (${snapshot.appVersionCode})")
            val manufacturer = SensitiveDataFilter.redact(snapshot.deviceManufacturer).trim()
            val model = SensitiveDataFilter.redact(snapshot.deviceModel).trim()
            val deviceLabel = listOf(manufacturer, model).filter { it.isNotEmpty() }.joinToString(" ")
            appendLine("Device model: ${deviceLabel.ifEmpty { UNKNOWN }}")
            appendLine("Android: ${SensitiveDataFilter.redact(snapshot.androidRelease)} (API ${snapshot.androidSdk})")
            appendLine()
            appendLine("Logs (last ${snapshot.logs.size} lines):")
            if (snapshot.logs.isEmpty()) {
                appendLine(NO_LOG_ENTRIES)
            } else {
                snapshot.logs.forEach { line ->
                    appendLine(SensitiveDataFilter.redact(line))
                }
            }
        }

    const val HEADER = "Stozhar diagnostic report"
    const val UNKNOWN = "unknown"
}
