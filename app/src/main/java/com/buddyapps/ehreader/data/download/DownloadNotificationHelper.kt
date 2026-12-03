package com.buddyapps.ehreader.data.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.app.NotificationManagerCompat
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import com.buddyapps.ehreader.MainActivity
import androidx.work.ForegroundInfo
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository
) {
    private val notificationManager: NotificationManager? =
        context.getSystemService(NotificationManager::class.java)

    fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.download_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.download_channel_desc)
            setShowBadge(false)
        }
        notificationManager?.createNotificationChannel(channel)
        val completion = NotificationChannel(
            COMPLETION_CHANNEL_ID,
            context.getString(R.string.download_completion_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = context.getString(R.string.download_completion_channel_desc) }
        notificationManager?.createNotificationChannel(completion)
    }

    fun createForegroundInfo(
        gid: Long,
        title: String,
        downloaded: Int,
        total: Int
    ): ForegroundInfo {
        ensureChannel()
        val progressText = if (total > 0) {
            context.getString(R.string.download_progress_text, downloaded, total)
        } else {
            context.getString(R.string.download_preparing)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(progressText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(total.coerceAtLeast(1), downloaded.coerceAtLeast(0), total <= 0)
            .build()

        val notificationId = notificationIdFor(gid)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    fun notifyCompletion(gid: Long, title: String, success: Boolean) {
        if (success && !settingsRepository.shouldNotifyDownloadComplete()) return
        if (!success && !settingsRepository.shouldNotifyDownloadFailure()) return
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        ensureChannel()
        val text = if (success) {
            context.getString(R.string.download_complete_notif)
        } else {
            context.getString(R.string.download_failed_notif)
        }
        val icon = if (success) {
            android.R.drawable.stat_sys_download_done
        } else {
            android.R.drawable.stat_notify_error
        }
        val openApp = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationIdFor(gid),
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, COMPLETION_CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        runCatching {
            notificationManager?.notify(-notificationIdFor(gid), notification)
        }
    }

    private fun notificationIdFor(gid: Long): Int =
        if (gid in 1..Int.MAX_VALUE.toLong()) gid.toInt() else ((gid xor (gid ushr 32)).toInt() and Int.MAX_VALUE).coerceAtLeast(1)

    companion object {
        const val CHANNEL_ID = "eh_reader_downloads"
        const val COMPLETION_CHANNEL_ID = "eh_reader_download_completions"
    }
}
