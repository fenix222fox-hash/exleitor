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
import kotlinx.coroutines.CancellationException
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceException
import java.io.IOException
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
            val latest = buildList {
                var cursor: String? = null
                for (pageIndex in 0 until MAX_SCAN_PAGES) {
                    val page = source.search(SearchFilter(), cursor)
                    addAll(page.items)
                    if (!page.hasMore || page.nextCursor.isNullOrBlank()) break
                    cursor = page.nextCursor
                }
            }.distinctBy { it.gid }.take(MAX_TRACKED)
            if (latest.isEmpty()) return@withContext Result.success()
            val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val hadBaseline = prefs.contains(KEY_SEEN)
            val previous = runCatching {
                val json = JSONArray(prefs.getString(KEY_SEEN, "[]"))
                List(json.length()) { json.getLong(it) }.toSet()
            }.getOrDefault(emptySet())
            if (!hadBaseline) {
                prefs.edit().putString(KEY_SEEN, JSONArray(latest.map { it.gid }).toString()).apply()
                return@withContext Result.success()
            }
            val newItems = latest.filter { it.gid !in previous }
            val notified = newItems.take(MAX_NOTICE_ITEMS)
            if (notified.isNotEmpty() && showNotification(notified.size, notified.first().title)) {
                val tracked = (previous + notified.map { it.gid }).toList().takeLast(MAX_TRACKED * 5)
                prefs.edit().putString(KEY_SEEN, JSONArray(tracked).toString()).apply()
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: SourceException) {
            if (e.error is SourceError.Offline || e.error is SourceError.Timeout || e.error is SourceError.RateLimited || e.error is SourceError.ServiceUnavailable) Result.retry() else Result.success()
        } catch (e: IOException) {
            Result.retry()
        } catch (_: Exception) {
            Result.success()
        }
    }

    private fun showNotification(count: Int, sampleTitle: String): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) return false
        val manager = applicationContext.getSystemService(android.app.NotificationManager::class.java) ?: return false
        manager.createNotificationChannel(
            android.app.NotificationChannel(CHANNEL_ID, applicationContext.getString(R.string.new_gallery_channel), android.app.NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = applicationContext.getString(R.string.new_gallery_channel_desc)
            }
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle(applicationContext.getString(R.string.new_gallery_notification_title))
            .setContentText(if (count == 1) applicationContext.getString(R.string.new_gallery_notification_single, sampleTitle) else applicationContext.getString(R.string.new_gallery_notification_text, count))
            .setAutoCancel(true)
            .build()
        return runCatching {
            NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    companion object {
        const val UNIQUE_WORK_NAME = "new_gallery_notifications"
        const val CHANNEL_ID = "eh_reader_new_galleries"
        private const val NOTIFICATION_ID = 6201
        private const val MAX_TRACKED = 500
        private const val MAX_SCAN_PAGES = 20
        private const val MAX_NOTICE_ITEMS = 9
        private const val PREFS = "new_gallery_notifications"
        private const val KEY_SEEN = "seen_gallery_ids"
    }
}
