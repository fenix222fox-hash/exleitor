package com.buddyapps.ehreader.data.repository

import android.content.Context
import com.buddyapps.ehreader.data.local.DownloadEntity
import com.buddyapps.ehreader.data.local.DownloadedPageEntity
import com.buddyapps.ehreader.data.local.GalleryEntity
import com.buddyapps.ehreader.data.local.LibraryDao
import com.buddyapps.ehreader.domain.model.DownloadStatus
import com.buddyapps.ehreader.domain.model.DownloadedGallery
import com.buddyapps.ehreader.domain.model.EhCategory
import com.buddyapps.ehreader.domain.model.GalleryDetail
import com.buddyapps.ehreader.domain.model.GalleryPage
import com.buddyapps.ehreader.domain.model.GallerySummary
import com.buddyapps.ehreader.domain.model.SourceSite
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryRepository @Inject constructor(
    private val dao: LibraryDao,
    @ApplicationContext private val context: Context
) {

    fun observeFavorites(): Flow<List<GallerySummary>> =
        dao.observeFavorites().map { list -> list.map { it.toSummary() } }

    fun observeHistory(): Flow<List<Pair<GallerySummary, Int>>> =
        dao.observeHistory().map { list -> list.map { it.toSummary() to it.lastReadPage } }

    fun observeIsFavorite(gid: Long): Flow<Boolean> =
        dao.observeGallery(gid).map { it?.isFavorite == true }

    fun observeLastReadPage(gid: Long): Flow<Int> =
        dao.observeGallery(gid).map { it?.lastReadPage ?: 1 }

    fun observeDownloads(): Flow<List<DownloadedGallery>> =
        dao.observeDownloads().map { list -> list.map { it.toDomain() } }

    fun observeDownload(gid: Long): Flow<DownloadedGallery?> =
        dao.observeDownload(gid).map { it?.toDomain() }

    suspend fun getLastReadPage(gid: Long): Int =
        dao.getGallery(gid)?.lastReadPage ?: 1

    suspend fun toggleFavorite(detail: GalleryDetail): Boolean {
        val existing = dao.getGallery(detail.gid)
        val newFav = !(existing?.isFavorite ?: false)
        val now = System.currentTimeMillis()
        if (existing == null) {
            dao.upsertGallery(
                detail.toEntity(
                    isFavorite = newFav,
                    favoritedAt = if (newFav) now else 0L
                )
            )
        } else {
            dao.updateFavorite(detail.gid, newFav, if (newFav) now else 0L)
        }
        return newFav
    }

    suspend fun saveProgress(summary: GallerySummary, page: Int) {
        val existing = dao.getGallery(summary.gid)
        val now = System.currentTimeMillis()
        if (existing == null) {
            dao.upsertGallery(
                summary.toEntity(lastReadPage = page, lastReadAt = now)
            )
        } else {
            dao.updateReadingProgress(summary.gid, page, now)
        }
    }

    suspend fun updateProgressOnly(gid: Long, page: Int) {
        if (dao.getGallery(gid) != null) {
            dao.updateReadingProgress(gid, page, System.currentTimeMillis())
        }
    }

    suspend fun getOfflinePages(gid: Long): List<GalleryPage> {
        return dao.getDownloadedPages(gid).mapNotNull { entity ->
            val file = File(entity.localPath)
            if (file.exists() && file.length() > 0L) {
                GalleryPage(
                    pageNumber = entity.pageNumber,
                    viewerUrl = entity.viewerUrl,
                    imageToken = entity.imageToken,
                    thumbnailUrl = entity.localPath,
                    resolvedImageUrl = entity.localPath,
                    localFilePath = entity.localPath
                )
            } else {
                null
            }
        }
    }

    suspend fun getOfflinePageMap(gid: Long): Map<Int, String> {
        return dao.getDownloadedPages(gid)
            .filter { File(it.localPath).let { f -> f.exists() && f.length() > 0L } }
            .associate { it.pageNumber to it.localPath }
    }

    suspend fun deleteDownload(gid: Long) = withContext(Dispatchers.IO) {
        dao.deleteDownloadedPages(gid)
        dao.deleteDownload(gid)
        val dir = File(context.filesDir, "downloads/$gid")
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    fun getGalleryDownloadDir(gid: Long): File {
        val dir = File(context.filesDir, "downloads/$gid")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun GalleryEntity.toSummary(): GallerySummary = GallerySummary(
        gid = gid,
        token = token,
        title = title,
        coverUrl = coverUrl,
        category = runCatching { EhCategory.valueOf(category) }.getOrDefault(EhCategory.MISC),
        uploader = uploader,
        rating = rating,
        pageCount = pageCount,
        postedAt = postedAt,
        sourceSite = runCatching { SourceSite.valueOf(sourceSite) }.getOrDefault(SourceSite.E_HENTAI)
    )

    private fun GalleryDetail.toEntity(
        isFavorite: Boolean = false,
        favoritedAt: Long = 0L,
        lastReadPage: Int = 1,
        lastReadAt: Long = 0L
    ): GalleryEntity = GalleryEntity(
        gid = gid,
        token = token,
        title = title,
        subtitle = subtitle,
        coverUrl = coverUrl,
        category = category.name,
        uploader = uploader,
        rating = rating,
        pageCount = pageCount,
        postedAt = postedAt,
        language = language,
        fileSize = fileSize,
        sourceSite = sourceSite.name,
        isFavorite = isFavorite,
        favoritedAt = favoritedAt,
        lastReadPage = lastReadPage,
        lastReadAt = lastReadAt
    )

    private fun GallerySummary.toEntity(
        isFavorite: Boolean = false,
        favoritedAt: Long = 0L,
        lastReadPage: Int = 1,
        lastReadAt: Long = 0L
    ): GalleryEntity = GalleryEntity(
        gid = gid,
        token = token,
        title = title,
        subtitle = "",
        coverUrl = coverUrl,
        category = category.name,
        uploader = uploader,
        rating = rating,
        pageCount = pageCount,
        postedAt = postedAt,
        language = "",
        fileSize = "",
        sourceSite = sourceSite.name,
        isFavorite = isFavorite,
        favoritedAt = favoritedAt,
        lastReadPage = lastReadPage,
        lastReadAt = lastReadAt
    )

    private fun DownloadEntity.toDomain(): DownloadedGallery = DownloadedGallery(
        gid = gid,
        token = token,
        title = title,
        coverUrl = coverUrl,
        category = runCatching { EhCategory.valueOf(category) }.getOrDefault(EhCategory.MISC),
        pageCount = pageCount,
        downloadedPages = downloadedPages,
        status = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.FAILED),
        errorMessage = errorMessage,
        updatedAt = updatedAt
    )
}
