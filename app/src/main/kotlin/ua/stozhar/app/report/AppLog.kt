package ua.stozhar.app.report

import android.content.Context
import android.util.Log
import java.io.File
import java.io.IOException

/**
 * App-owned diagnostic logger. It writes to the in-process logcat and to a
 * bounded file in the app's private storage so reports can include logs from
 * earlier sessions. It must only be called with fixed, non-sensitive messages.
 */
object AppLog {
    private const val TAG = "Stozhar"
    private const val LOG_FILE_DIR = "logs"
    private const val LOG_FILE_NAME = "stozhar.log"

    @Volatile
    private var rollingLog: RollingLogFile? = null

    fun init(context: Context) {
        val logFile = File(File(context.applicationContext.filesDir, LOG_FILE_DIR), LOG_FILE_NAME)
        rollingLog = RollingLogFile(logFile)
    }

    fun info(message: String) {
        Log.i(TAG, message)
        append("I", message)
    }

    fun warn(message: String) {
        Log.w(TAG, message)
        append("W", message)
    }

    fun error(message: String) {
        Log.e(TAG, message)
        append("E", message)
    }

    fun recentLines(limit: Int = RollingLogFile.DEFAULT_TAIL_LINES): List<String> {
        val log = rollingLog ?: return emptyList()
        return try {
            log.tail(limit)
        } catch (e: IOException) {
            Log.w(TAG, "failed to read app log: ${e.message}")
            emptyList()
        }
    }

    private fun append(
        level: String,
        message: String,
    ) {
        val log = rollingLog ?: return
        try {
            log.append(level, TAG, message)
        } catch (e: IOException) {
            Log.w(TAG, "failed to write app log: ${e.message}")
        }
    }
}
