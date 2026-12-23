package ua.stozhar.core.download

import android.content.Context
import android.text.format.Formatter
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Formats update check statuses, dates and sizes for UI and notifications.
 *
 * All user-visible labels come from `res/values/strings.xml` (Ukrainian). The
 * date and byte-size helpers are pure JVM functions so they can be verified in
 * local unit tests.
 */
object UpdateCheckFormatter {
    private const val DATE_PATTERN = "dd.MM.yyyy"
    private const val BYTES_PER_KB = 1024L
    private const val BYTES_PER_MB = BYTES_PER_KB * BYTES_PER_KB
    private const val BYTES_PER_GB = BYTES_PER_MB * BYTES_PER_KB

    /** Returns the Ukrainian status label for [status]. */
    fun statusText(
        context: Context,
        status: PackUpdateStatus,
    ): String =
        when (status) {
            PackUpdateStatus.UPDATE_AVAILABLE -> context.getString(R.string.update_status_available)
            PackUpdateStatus.UP_TO_DATE -> context.getString(R.string.update_status_up_to_date)
            PackUpdateStatus.FAILED -> context.getString(R.string.update_status_failed)
        }

    /**
     * Formats the date and size metadata of [info] as a compact string, or
     * returns `null` when neither value is available.
     */
    fun formatMeta(
        context: Context,
        info: PackUpdateInfo,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String? {
        val date = info.availablePublishedAt?.let { formatDate(it, zoneId) }
        val size = info.availableSizeBytes?.let { Formatter.formatShortFileSize(context, it) }
        return when {
            date != null && size != null -> context.getString(R.string.update_meta_date_and_size, date, size)
            date != null -> date
            size != null -> size
            else -> null
        }
    }

    /** Formats an [Instant] as `dd.MM.yyyy` in [zoneId]. */
    fun formatDate(
        instant: Instant,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String =
        DateTimeFormatter
            .ofPattern(DATE_PATTERN, Locale.ROOT)
            .withZone(zoneId)
            .format(instant)

    /**
     * Pure-JVM byte size formatter for non-Android callers and unit tests.
     * Android UI code should prefer [Formatter.formatShortFileSize].
     */
    fun formatSizeBytes(bytes: Long): String =
        when {
            bytes >= BYTES_PER_GB -> String.format(Locale.ROOT, "%.1f GB", bytes.toDouble() / BYTES_PER_GB)
            bytes >= BYTES_PER_MB -> String.format(Locale.ROOT, "%.1f MB", bytes.toDouble() / BYTES_PER_MB)
            bytes >= BYTES_PER_KB -> String.format(Locale.ROOT, "%.1f KB", bytes.toDouble() / BYTES_PER_KB)
            else -> "$bytes B"
        }
}
