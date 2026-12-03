package com.buddyapps.ehreader.data.notification

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.domain.model.SearchFilter
import com.buddyapps.ehreader.domain.source.HentaiSource
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

@HiltWorker
class NewGalleryNotificationWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val source: HentaiSource,
    private val settings: SettingsRepository
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!settings.settings.value.notifyUpdates) return@withContext Result.success()
        try {
            val latest = source.search(SearchFilter(), null).items.take(MAX_TRACKED)
            if (latest.isEmpty()) return@withContext Result.retry()
            val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val previous = runCatching {
                val json = JSONArray(prefs.getString(KEY_SEEN, "[]"))
                List(json.length()) { json.getLong(it) }.toSet()
            }.getOrDefault(emptySet())
            val currentIds = latest.map { it.gid }.toSet()
            if (prefs.contains(KEY_SEEN)) {
                val newItems = latest.filter { it.gid !in previous }.take(MAX_NOTICE_ITEMS)
                if (newItems.isNotEmpty()) showNotification(newItems.size, newItems.first().title)
            }
            prefs.edit().putString(KEY_SEEN, JSONArray(currentIds.toList()).toString()).apply()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun showNotification(count: Int, sampleTitle: String) {
        if (Build.VERSION.SDK_INT >= 33 && applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = applicationContext.getSystemService(android.app.NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            android.app.NotificationChannel(CHANNEL_ID, applicationContext.getString(R.string.new_gallery_channel), android.app.NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = applicationContext.getString(R.string.new_gallery_channel_desc)
            }
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle(applicationContext.getString(R.string.new_gallery_notification_title))
            .setContentText(applicationContext.getString(R.string.new_gallery_notification_text, count))
            .setStyle(NotificationCompat.BigTextStyle().bigText("$sampleTitle (+${count - 1})"))
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification) }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "new_gallery_notifications"
        const val CHANNEL_ID = "eh_reader_new_galleries"
        private const val NOTIFICATION_ID = 6201
        private const val MAX_TRACKED = 100
        private const val MAX_NOTICE_ITEMS = 9
        private const val PREFS = "new_gallery_notifications"
        private const val KEY_SEEN = "seen_gallery_ids"
    }
}
