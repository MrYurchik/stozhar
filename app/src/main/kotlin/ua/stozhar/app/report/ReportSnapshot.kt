package ua.stozhar.app.report

/**
 * Allow-list of diagnostic data exported by the "Export report" feature.
 *
 * Only the app version, the device model, the Android release and the app's own
 * log lines are part of a report. Coordinates, map markers (bookmarks) and chat
 * text are intentionally absent from this type and must never be added here.
 */
data class ReportSnapshot(
    val generatedAt: String,
    val appVersionName: String,
    val appVersionCode: Long,
    val deviceManufacturer: String,
    val deviceModel: String,
    val androidRelease: String,
    val androidSdk: Int,
    val logs: List<String>,
)
