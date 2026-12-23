package ua.stozhar.app.report

import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Collects the allow-listed diagnostic snapshot and saves it as a plain-text
 * file. On Android 10+ the report goes to the public Downloads/Stozhar folder
 * through MediaStore; on older releases it goes to the app-specific external
 * files directory, which needs no storage permission.
 */
class ReportExporter(
    private val context: Context,
    private val clock: Clock = Clock.systemUTC(),
) {
    @Throws(IOException::class)
    fun export(): ExportedReport {
        AppLog.info("report export started")
        val now = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS)
        val version = appVersion()
        val snapshot =
            ReportSnapshot(
                generatedAt = now.toString(),
                appVersionName = version.name,
                appVersionCode = version.code,
                deviceManufacturer = Build.MANUFACTURER.orEmpty().ifBlank { ReportFormatter.UNKNOWN },
                deviceModel = Build.MODEL.orEmpty().ifBlank { ReportFormatter.UNKNOWN },
                androidRelease =
                    Build.VERSION.RELEASE
                        .orEmpty()
                        .ifBlank { ReportFormatter.UNKNOWN },
                androidSdk = Build.VERSION.SDK_INT,
                logs = AppLog.recentLines(),
            )
        val content = ReportFormatter.format(snapshot)
        val fileName = "stozhar-report-${FILE_TIME_FORMATTER.format(now)}.txt"
        val displayPath = writeReport(content, fileName)
        AppLog.info("report export completed")
        return ExportedReport(fileName = fileName, displayPath = displayPath)
    }

    private fun appVersion(): AppVersion {
        val packageInfo: PackageInfo =
            try {
                packageInfo()
            } catch (e: PackageManager.NameNotFoundException) {
                AppLog.warn("package info unavailable: ${e.message}")
                return AppVersion(name = ReportFormatter.UNKNOWN, code = 0L)
            }
        return AppVersion(
            name = packageInfo.versionName ?: ReportFormatter.UNKNOWN,
            code = PackageInfoCompat.getLongVersionCode(packageInfo),
        )
    }

    @Suppress("DEPRECATION")
    private fun packageInfo(): PackageInfo {
        val packageManager = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            packageManager.getPackageInfo(context.packageName, 0)
        }
    }

    @Throws(IOException::class)
    private fun writeReport(
        content: String,
        fileName: String,
    ): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeToDownloads(content, fileName)
        } else {
            writeToAppExternalFiles(content, fileName)
        }

    private fun writeToAppExternalFiles(
        content: String,
        fileName: String,
    ): String {
        val baseDir = context.getExternalFilesDir(EXTERNAL_REPORTS_DIR) ?: File(context.filesDir, EXTERNAL_REPORTS_DIR)
        if (!baseDir.isDirectory && !baseDir.mkdirs()) {
            throw IOException("could not create report directory: ${baseDir.absolutePath}")
        }
        val file = File(baseDir, fileName)
        file.writeText(content, Charsets.UTF_8)
        return file.absolutePath
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeToDownloads(
        content: String,
        fileName: String,
    ): String {
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOADS_SUBDIR"
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values =
            ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, MIME_TYPE_TEXT)
                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
        val uri =
            resolver.insert(collection, values)
                ?: throw IOException("could not create report file in $relativePath")
        try {
            val stream = openReportStream(uri, relativePath)
            stream.use { output ->
                output.write(content.toByteArray(Charsets.UTF_8))
            }
            val completed =
                ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
            resolver.update(uri, completed, null, null)
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            throw e
        }
        return "$relativePath/$fileName"
    }

    private fun openReportStream(
        uri: Uri,
        relativePath: String,
    ): OutputStream =
        context.contentResolver.openOutputStream(uri)
            ?: throw IOException("could not open report file in $relativePath")

    private data class AppVersion(
        val name: String,
        val code: Long,
    )

    companion object {
        private const val EXTERNAL_REPORTS_DIR = "reports"
        private const val DOWNLOADS_SUBDIR = "Stozhar"
        private const val MIME_TYPE_TEXT = "text/plain"
        private val FILE_TIME_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC)
    }
}

/** Result of a successful report export. */
data class ExportedReport(
    val fileName: String,
    val displayPath: String,
)
