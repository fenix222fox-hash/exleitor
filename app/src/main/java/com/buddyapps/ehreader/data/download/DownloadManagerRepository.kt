package com.buddyapps.ehreader.data.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.BackoffPolicy
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.buddyapps.ehreader.data.local.DownloadEntity
import com.buddyapps.ehreader.data.local.LibraryDao
import com.buddyapps.ehreader.data.repository.LibraryRepository
import com.buddyapps.ehreader.domain.model.DownloadStatus
import com.buddyapps.ehreader.domain.model.GalleryDetail
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadManagerRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val libraryDao: LibraryDao,
    private val libraryRepository: LibraryRepository
) {
    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)
    private val locks = ConcurrentHashMap<Long, Mutex>()

    suspend fun enqueueOrResume(detail: GalleryDetail) = withDownloadLock(detail.gid) {
        val workName = GalleryDownloadWorker.uniqueWorkName(detail.gid)
        val activeWork = workManager.getWorkInfosForUniqueWorkFlow(workName).first().any { !it.state.isFinished }
        if (activeWork) return@withDownloadLock
        val existing = libraryDao.getDownload(detail.gid)
        if (existing?.status == DownloadStatus.COMPLETED.name) return@withDownloadLock
        val alreadyPages = libraryRepository.getOfflinePageMap(detail.gid).size
        libraryDao.upsertDownload(
            DownloadEntity(
                gid = detail.gid,
                token = detail.token,
                title = detail.title,
                coverUrl = detail.coverUrl,
                category = detail.category.name,
                pageCount = detail.pageCount,
                downloadedPages = maxOf(alreadyPages, existing?.downloadedPages ?: 0),
                status = DownloadStatus.QUEUED.name,
                errorMessage = null,
                updatedAt = System.currentTimeMillis(),
                sourceSite = detail.sourceSite.name
            )
        )
        enqueueWorker(detail.gid, detail.token, detail.title)
    }

    suspend fun resumeById(gid: Long) = withDownloadLock(gid) {
        val existing = libraryDao.getDownload(gid) ?: return@withDownloadLock
        if (existing.status == DownloadStatus.COMPLETED.name) return@withDownloadLock
        // Espera o worker anterior terminar o cancelamento antes de enfileirar de novo.
        waitForWorkFinished(GalleryDownloadWorker.uniqueWorkName(gid))
        val latest = libraryDao.getDownload(gid) ?: return@withDownloadLock
        if (latest.status == DownloadStatus.COMPLETED.name) return@withDownloadLock
        libraryDao.markDownloadQueued(gid, System.currentTimeMillis())
        enqueueWorker(latest.gid, latest.token, latest.title)
    }

    suspend fun pauseDownload(gid: Long) = withDownloadLock(gid) {
        val changed = libraryDao.setDownloadStatusIfActive(
            gid,
            DownloadStatus.PAUSED.name,
            null,
            System.currentTimeMillis()
        )
        if (changed == 0) return@withDownloadLock
        awaitCancellation(GalleryDownloadWorker.uniqueWorkName(gid))
        val after = libraryDao.getDownload(gid)
        if (after?.status == DownloadStatus.COMPLETED.name || after?.status == DownloadStatus.FAILED.name) return@withDownloadLock
        if (after?.status == DownloadStatus.QUEUED.name) return@withDownloadLock
    }

    suspend fun cancelAndDelete(gid: Long): List<String> = withDownloadLock(gid) {
        awaitCancellation(GalleryDownloadWorker.uniqueWorkName(gid))
        libraryRepository.deleteDownload(gid)
    }

    private suspend fun awaitCancellation(name: String) {
        val operation = workManager.cancelUniqueWork(name)
        withContext(Dispatchers.IO) { operation.result.get() }
        waitForWorkFinished(name)
    }

    private suspend fun waitForWorkFinished(name: String) {
        workManager.getWorkInfosForUniqueWorkFlow(name).first { infos -> infos.isEmpty() || infos.all { it.state.isFinished } }
    }

    private suspend fun <T> withDownloadLock(gid: Long, block: suspend () -> T): T {
        val mutex = locks.getOrPut(gid) { Mutex() }
        return mutex.withLock { block() }
    }

    private fun enqueueWorker(gid: Long, token: String, title: String) {
        val input = Data.Builder()
            .putLong(GalleryDownloadWorker.KEY_GID, gid)
            .putString(GalleryDownloadWorker.KEY_TOKEN, token)
            .putString(GalleryDownloadWorker.KEY_TITLE, title)
            .build()

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<GalleryDownloadWorker>()
            .setInputData(input)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniqueWork(
            GalleryDownloadWorker.uniqueWorkName(gid),
            ExistingWorkPolicy.KEEP,
            request
        )
    }
}
