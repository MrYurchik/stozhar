package ua.stozhar.core.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.Formatter
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ForegroundInfo
import ua.stozhar.core.model.PackState

/**
 * Progress and result notifications of the downloader.
 *
 * The foreground notification is updated in place through
 * [foregroundInfo], which the worker passes to `CoroutineWorker.setForeground`
 * for WorkManager foreground work. Completion, failure and pause alerts use a
 * separate notification id and are posted only when the app holds
 * `POST_NOTIFICATIONS` on Android 13+. All user-visible text comes from
 * `res/values/strings.xml` (Ukrainian).
 */
class DownloadNotifications(
    context: Context,
) {
    private val appContext: Context = context.applicationContext
    private val manager: NotificationManagerCompat = NotificationManagerCompat.from(appContext)

    init {
        createChannel()
    }

    /**
     * Builds the [ForegroundInfo] for the ongoing download notification.
     * WorkManager removes it when the worker stops.
     */
    fun foregroundInfo(
        record: DownloadRecord,
        downloadedBytes: Long,
        totalBytes: Long?,
        state: PackState = PackState.DOWNLOADING,
    ): ForegroundInfo {
        val notification = progressNotification(record, downloadedBytes, totalBytes, state)
        val id = progressNotificationId(record.packId)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(id, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id, notification)
        }
    }

    /** Posts a one-shot notification for a finished, failed or paused download. */
    fun notifyFinished(
        record: DownloadRecord,
        state: PackState,
        errorCode: String? = null,
    ) {
        if (!canPostNotifications(appContext)) return
        try {
            val notification = resultNotification(record, state, errorCode)
            manager.notify(resultNotificationId(record.packId), notification)
        } catch (ignored: SecurityException) {
            // The permission may be revoked between the check and notify();
            // the download result is still persisted in the downloads table.
        }
    }

    /**
     * Posts a single notification announcing available pack updates.
     *
     * No download is started automatically; tapping opens the app so the user
     * can inspect the date and size before updating.
     */
    fun notifyUpdatesAvailable(updates: List<PackUpdateInfo>) {
        if (updates.isEmpty() || !canPostNotifications(appContext)) return
        try {
            val notification =
                buildUpdatesAvailableNotification(appContext, updates, resultContentIntent())
            manager.notify(UPDATE_NOTIFICATION_ID, notification)
        } catch (ignored: SecurityException) {
            // The permission may be revoked between the check and notify();
            // update snapshots remain stored in UpdateCheckStore.
        }
    }

    private fun createChannel() {
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                appContext.getString(R.string.download_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = appContext.getString(R.string.download_channel_description)
                setShowBadge(false)
            }
        manager.createNotificationChannel(channel)
    }

    private fun progressNotification(
        record: DownloadRecord,
        downloadedBytes: Long,
        totalBytes: Long?,
        state: PackState,
    ): Notification {
        val title = appContext.getString(R.string.download_notification_title, record.fileName)
        val text =
            when (state) {
                PackState.VERIFYING -> appContext.getString(R.string.download_notification_verifying, record.fileName)
                else -> progressText(downloadedBytes, totalBytes)
            }
        val knownTotal = totalBytes?.takeIf { it > 0L }
        val isVerifying = state == PackState.VERIFYING
        val progress =
            knownTotal?.let { total ->
                ((downloadedBytes * PERCENT_MAX) / total).toInt().coerceIn(0, PERCENT_MAX)
            } ?: 0
        val builder =
            NotificationCompat
                .Builder(appContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentText(text)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (knownTotal != null && !isVerifying) {
            builder.setProgress(PROGRESS_MAX, progress, false)
        } else {
            builder.setProgress(PROGRESS_MAX, 0, true)
        }
        return builder.build()
    }

    private fun resultNotification(
        record: DownloadRecord,
        state: PackState,
        errorCode: String?,
    ): Notification {
        val title = appContext.getString(R.string.download_notification_title, record.fileName)
        val (text, icon) =
            when (state) {
                PackState.INSTALLED -> {
                    appContext.getString(R.string.download_notification_installed, record.fileName) to
                        android.R.drawable.stat_sys_download_done
                }

                PackState.PAUSED -> {
                    appContext.getString(R.string.download_notification_paused) to
                        android.R.drawable.stat_sys_download
                }

                else -> {
                    val reason =
                        when (val message = resolveFailureMessage(errorCode)) {
                            is FailureMessage.Http -> {
                                appContext.getString(R.string.download_error_http, message.statusCode)
                            }

                            is FailureMessage.Resource -> {
                                appContext.getString(message.resId)
                            }
                        }
                    appContext.getString(R.string.download_notification_failed, reason) to
                        android.R.drawable.stat_notify_error
                }
            }
        return NotificationCompat
            .Builder(appContext, CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(resultContentIntent())
            .build()
    }

    private fun resultContentIntent(): PendingIntent? {
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName) ?: return null
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            appContext,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun progressText(
        downloadedBytes: Long,
        totalBytes: Long?,
    ): String {
        val downloadedText = Formatter.formatShortFileSize(appContext, downloadedBytes)
        return if (totalBytes != null && totalBytes > 0L) {
            appContext.getString(
                R.string.download_notification_progress,
                downloadedText,
                Formatter.formatShortFileSize(appContext, totalBytes),
            )
        } else {
            appContext.getString(R.string.download_notification_progress_unknown, downloadedText)
        }
    }

    /** Returns the notification id of the ongoing progress notification for [packId]. */
    fun progressNotificationId(packId: String): Int = PROGRESS_ID_BASE + (packId.hashCode() and ID_MASK)

    /** Returns the notification id of the result notification for [packId]. */
    fun resultNotificationId(packId: String): Int = RESULT_ID_BASE + (packId.hashCode() and ID_MASK)

    companion object {
        /** Notification channel of all download notifications. */
        const val CHANNEL_ID: String = "stozhar_downloads"
        private const val PROGRESS_ID_BASE = 0x5700
        private const val RESULT_ID_BASE = 0x6700
        private const val UPDATE_NOTIFICATION_ID = 0x7700
        private const val ID_MASK = 0x0FFF
        private const val PERCENT_MAX = 100
        private const val PROGRESS_MAX = 100
        private const val HTTP_CODE_PREFIX = "http_"

        internal fun resolveFailureMessage(errorCode: String?): FailureMessage =
            when {
                errorCode == NetworkBlockReason.WIFI_REQUIRED.code -> {
                    FailureMessage.Resource(R.string.download_error_wifi_required)
                }

                errorCode == NetworkBlockReason.NO_NETWORK.code -> {
                    FailureMessage.Resource(R.string.download_error_no_network)
                }

                errorCode == DownloadFailure.CODE_INSUFFICIENT_SPACE -> {
                    FailureMessage.Resource(R.string.download_error_insufficient_space)
                }

                errorCode == DownloadFailure.CODE_INTEGRITY -> {
                    FailureMessage.Resource(R.string.download_error_integrity)
                }

                errorCode == DownloadFailure.CODE_IO -> {
                    FailureMessage.Resource(R.string.download_error_io)
                }

                errorCode == DownloadFailure.CODE_STORAGE -> {
                    FailureMessage.Resource(R.string.download_error_storage)
                }

                errorCode != null && errorCode.startsWith(HTTP_CODE_PREFIX) -> {
                    val status = errorCode.removePrefix(HTTP_CODE_PREFIX).toIntOrNull()
                    if (status != null) {
                        FailureMessage.Http(status)
                    } else {
                        FailureMessage.Resource(R.string.download_error_unknown)
                    }
                }

                else -> {
                    FailureMessage.Resource(R.string.download_error_unknown)
                }
            }
    }

    internal sealed interface FailureMessage {
        data class Resource(
            val resId: Int,
        ) : FailureMessage

        data class Http(
            val statusCode: Int,
        ) : FailureMessage
    }
}

private fun buildUpdatesAvailableNotification(
    context: Context,
    updates: List<PackUpdateInfo>,
    contentIntent: PendingIntent?,
): Notification {
    val title = context.getString(R.string.update_notification_title)
    val text =
        if (updates.size == 1) {
            val single = updates.first()
            val label = single.resolvedFileName ?: single.packId
            val meta = UpdateCheckFormatter.formatMeta(context, single)
            if (meta != null) {
                context.getString(R.string.update_notification_single, label, meta)
            } else {
                label
            }
        } else {
            context.getString(R.string.update_notification_multiple, updates.size)
        }
    return NotificationCompat
        .Builder(context, DownloadNotifications.CHANNEL_ID)
        .setSmallIcon(android.R.drawable.stat_sys_download_done)
        .setContentTitle(title)
        .setContentText(text)
        .setAutoCancel(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setContentIntent(contentIntent)
        .build()
}

private fun canPostNotifications(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
