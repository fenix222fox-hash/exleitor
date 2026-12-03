package com.buddyapps.ehreader.data.download

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.buddyapps.ehreader.data.local.DownloadedPageEntity
import com.buddyapps.ehreader.data.local.LibraryDao
import com.buddyapps.ehreader.data.network.RequestCoordinator
import com.buddyapps.ehreader.data.repository.LibraryRepository
import com.buddyapps.ehreader.data.source.EHentaiSource
import com.buddyapps.ehreader.domain.model.DownloadStatus
import com.buddyapps.ehreader.domain.model.SourceException
import com.buddyapps.ehreader.domain.source.HentaiSource
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import kotlin.math.ceil

@HiltWorker
class GalleryDownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val hentaiSource: HentaiSource,
    private val libraryDao: LibraryDao,
    private val libraryRepository: LibraryRepository,
    private val okHttpClient: OkHttpClient,
    private val notificationHelper: DownloadNotificationHelper
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val gid = inputData.getLong(KEY_GID, -1L)
        val token = inputData.getString(KEY_TOKEN).orEmpty()
        if (gid <= 0L || token.isBlank()) return Result.failure()

        val downloadRecord = libraryDao.getDownload(gid)
        val title = downloadRecord?.title ?: inputData.getString(KEY_TITLE).orEmpty()

        runCatching {
            setForeground(notificationHelper.createForegroundInfo(gid, title, 0, downloadRecord?.pageCount ?: 0))
        }

        libraryDao.updateDownloadStatus(gid, DownloadStatus.DOWNLOADING.name, null, System.currentTimeMillis())

        return try {
            val detail = hentaiSource.gallery(gid, token)
            val totalPages = detail.pageCount.coerceAtLeast(1)
            val downloadDir = libraryRepository.getGalleryDownloadDir(gid)
            val existingPages = libraryDao.getDownloadedPages(gid)
                .filter { File(it.localPath).let { f -> f.exists() && f.length() > 0L } }
                .associateBy { it.pageNumber }

            var completedCount = existingPages.size
            libraryDao.updateDownloadProgress(gid, completedCount, totalPages, System.currentTimeMillis())
            runCatching {
                setForeground(notificationHelper.createForegroundInfo(gid, detail.title, completedCount, totalPages))
            }

            val totalChunks = ceil(totalPages / EHentaiSource.PAGE_CHUNK_SIZE.toDouble()).toInt().coerceAtLeast(1)
            for (chunkIndex in 0 until totalChunks) {
                if (isStopped) {
                    handleCancellationOrPause(gid)
                    return Result.success()
                }
                val chunk = hentaiSource.pages(gid, token, chunkIndex)
                for (page in chunk.pages) {
                    if (isStopped) {
                        handleCancellationOrPause(gid)
                        return Result.success()
                    }
                    val existing = existingPages[page.pageNumber]
                    if (existing != null) {
                        continue
                    }

                    val resolved = hentaiSource.resolvePageImage(page, preferOriginal = false)
                    val imageUrl = resolved.resolvedImageUrl ?: continue
                    val targetFile = downloadImageToFile(
                        url = imageUrl,
                        referer = page.viewerUrl,
                        destDir = downloadDir,
                        pageNumber = page.pageNumber
                    )
                    libraryDao.upsertDownloadedPage(
                        DownloadedPageEntity(
                            gid = gid,
                            pageNumber = page.pageNumber,
                            localPath = targetFile.absolutePath,
                            viewerUrl = page.viewerUrl,
                            imageToken = page.imageToken
                        )
                    )
                    completedCount++
                    libraryDao.updateDownloadProgress(gid, completedCount, totalPages, System.currentTimeMillis())
                    runCatching {
                        setForeground(
                            notificationHelper.createForegroundInfo(
                                gid,
                                detail.title,
                                completedCount,
                                totalPages
                            )
                        )
                    }
                }
            }

            libraryDao.updateDownloadStatus(gid, DownloadStatus.COMPLETED.name, null, System.currentTimeMillis())
            notificationHelper.notifyCompletion(gid, detail.title, success = true)
            Result.success()
        } catch (e: SourceException) {
            libraryDao.updateDownloadStatus(
                gid = gid,
                status = DownloadStatus.FAILED.name,
                errorMessage = e.message,
                updatedAt = System.currentTimeMillis()
            )
            notificationHelper.notifyCompletion(gid, title, success = false)
            Result.failure()
        } catch (e: Exception) {
            if (isStopped) {
                handleCancellationOrPause(gid)
                Result.success()
            } else {
                libraryDao.updateDownloadStatus(
                    gid = gid,
                    status = DownloadStatus.FAILED.name,
                    errorMessage = e.message,
                    updatedAt = System.currentTimeMillis()
                )
                notificationHelper.notifyCompletion(gid, title, success = false)
                Result.failure()
            }
        }
    }

    private suspend fun handleCancellationOrPause(gid: Long) {
        val current = libraryDao.getDownload(gid)
        if (current?.status == DownloadStatus.DOWNLOADING.name || current?.status == DownloadStatus.QUEUED.name) {
            libraryDao.updateDownloadStatus(gid, DownloadStatus.PAUSED.name, null, System.currentTimeMillis())
        }
    }

    private suspend fun downloadImageToFile(
        url: String,
        referer: String,
        destDir: File,
        pageNumber: Int
    ): File = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", RequestCoordinator.REALISTIC_USER_AGENT)
            .header("Referer", referer)
            .get()
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} ao baixar página $pageNumber")
            }
            val body = response.body ?: throw IllegalStateException("Corpo vazio ao baixar página $pageNumber")
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            val ext = when {
                contentType.contains("png") -> "png"
                contentType.contains("webp") -> "webp"
                contentType.contains("gif") -> "gif"
                else -> "jpg"
            }
            val outFile = File(destDir, "page_${pageNumber.toString().padStart(4, '0')}.$ext")
            val tempFile = File(destDir, "page_${pageNumber.toString().padStart(4, '0')}.tmp")
            body.byteStream().use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (outFile.exists()) outFile.delete()
            if (!tempFile.renameTo(outFile)) {
                tempFile.copyTo(outFile, overwrite = true)
                tempFile.delete()
            }
            outFile
        }
    }

    companion object {
        const val KEY_GID = "gid"
        const val KEY_TOKEN = "token"
        const val KEY_TITLE = "title"

        fun uniqueWorkName(gid: Long): String = "download_gallery_$gid"
    }
}
