package ua.stozhar.core.llm.benchmark

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Result of saving a CP-1 benchmark report bundle (JSON + Markdown). */
data class ExportedBenchmarkReport(
    val jsonFileName: String,
    val jsonDisplayPath: String,
    val jsonUri: Uri?,
    val markdownFileName: String,
    val markdownDisplayPath: String,
    val markdownUri: Uri?,
)

/**
 * Writes benchmark reports offline as both JSON and Markdown. On Android 10+
 * files are published under `Download/Stozhar/benchmark/` via MediaStore; on
 * Android 9 they are saved to the app-specific external files directory.
 */
class BenchmarkReportExporter(
    private val context: Context,
    private val clock: Clock = Clock.systemUTC(),
) {
    @Throws(IOException::class)
    fun export(report: BenchmarkReport): ExportedBenchmarkReport {
        val now = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS)
        val stamp = FILE_TIME_FORMATTER.format(now)
        val baseName = "stozhar-llm-benchmark-$stamp"
        val jsonName = "$baseName.json"
        val mdName = "$baseName.md"
        val jsonContent = BenchmarkReportFormatter.formatJson(report)
        val mdContent = BenchmarkReportFormatter.formatMarkdown(report)

        val jsonSaved = writeFile(jsonName, MIME_JSON, jsonContent)
        val mdSaved = writeFile(mdName, MIME_MARKDOWN, mdContent)

        return ExportedBenchmarkReport(
            jsonFileName = jsonName,
            jsonDisplayPath = jsonSaved.displayPath,
            jsonUri = jsonSaved.uri,
            markdownFileName = mdName,
            markdownDisplayPath = mdSaved.displayPath,
            markdownUri = mdSaved.uri,
        )
    }

    private fun writeFile(
        fileName: String,
        mimeType: String,
        content: String,
    ): SavedFile =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeToDownloads(fileName, mimeType, content)
        } else {
            writeToAppExternalFiles(fileName, content)
        }

    private fun writeToAppExternalFiles(
        fileName: String,
        content: String,
    ): SavedFile {
        val baseDir =
            context.getExternalFilesDir(EXTERNAL_REPORTS_DIR) ?: File(context.filesDir, EXTERNAL_REPORTS_DIR)
        if (!baseDir.isDirectory && !baseDir.mkdirs()) {
            throw IOException("could not create benchmark report directory: ${baseDir.absolutePath}")
        }
        val file = nextAvailableFile(baseDir, fileName)
        file.writeText(content, Charsets.UTF_8)
        return SavedFile(
            displayPath = file.absolutePath,
            uri = Uri.fromFile(file),
        )
    }

    private fun nextAvailableFile(
        dir: File,
        fileName: String,
    ): File {
        val initial = File(dir, fileName)
        if (!initial.exists()) {
            return initial
        }
        val dotIndex = fileName.lastIndexOf('.')
        val stem = if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
        val suffix = if (dotIndex > 0) fileName.substring(dotIndex) else ""
        var index = 1
        while (true) {
            val candidate = File(dir, "$stem-$index$suffix")
            if (!candidate.exists()) {
                return candidate
            }
            index += 1
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeToDownloads(
        fileName: String,
        mimeType: String,
        content: String,
    ): SavedFile {
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOADS_SUBDIR"
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values =
            ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
        val uri =
            resolver.insert(collection, values)
                ?: throw IOException("MediaStore rejected benchmark report: $fileName")
        writePendingDownload(resolver, uri, content)
        return SavedFile(
            displayPath = "$relativePath/$fileName",
            uri = uri,
        )
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writePendingDownload(
        resolver: android.content.ContentResolver,
        uri: Uri,
        content: String,
    ) {
        try {
            val stream = resolver.openOutputStream(uri)
            checkNotNull(stream) { "could not open output stream for $uri" }
            stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
            val ready = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            check(resolver.update(uri, ready, null, null) > 0) {
                "MediaStore failed to publish benchmark report: $uri"
            }
        } catch (error: IOException) {
            resolver.delete(uri, null, null)
            throw error
        } catch (error: IllegalStateException) {
            resolver.delete(uri, null, null)
            throw IOException(error.message, error)
        }
    }

    private data class SavedFile(
        val displayPath: String,
        val uri: Uri?,
    )

    private companion object {
        const val DOWNLOADS_SUBDIR = "Stozhar/benchmark"
        const val EXTERNAL_REPORTS_DIR = "benchmark-reports"
        const val MIME_JSON = "application/json"
        const val MIME_MARKDOWN = "text/markdown"
        val FILE_TIME_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC)
    }
}
