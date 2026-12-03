package com.buddyapps.ehreader.data.repository

import android.content.Context
import android.os.Environment
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.buddyapps.ehreader.data.settings.SettingsRepository
import java.io.OutputStream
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
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository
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

    suspend fun removeFavorite(gid: Long) {
        dao.updateFavorite(gid, false, 0L)
    }

    suspend fun removeFromHistory(gid: Long) {
        dao.clearReadingHistory(gid)
    }

    suspend fun getOfflinePages(gid: Long): List<GalleryPage> {
        return dao.getDownloadedPages(gid).mapNotNull { entity ->
            if (isDownloadedPageAvailable(entity.localPath)) {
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
            .filter { isDownloadedPageAvailable(it.localPath) }
            .associate { it.pageNumber to it.localPath }
    }

    suspend fun downloadedStorageBytes(): Long = withContext(Dispatchers.IO) {
        dao.getAllDownloadedPages().sumOf { page ->
            if (page.localPath.startsWith("content://")) {
                runCatching { DocumentFile.fromSingleUri(context, Uri.parse(page.localPath))?.length() ?: 0L }.getOrDefault(0L)
            } else File(page.localPath).length()
        }
    }

    suspend fun clearOldDownloads(keepNewest: Int = 5): Int = withContext(Dispatchers.IO) {
        val old = dao.getDownloadsOldestFirst().filter { it.status == DownloadStatus.COMPLETED.name }
        val targets = old.take((old.size - keepNewest).coerceAtLeast(0))
        targets.forEach { deleteDownload(it.gid) }
        targets.size
    }

    suspend fun deleteDownload(gid: Long) = withContext(Dispatchers.IO) {
        dao.getDownloadedPages(gid).filter { it.localPath.startsWith("content://") }.forEach { page ->
            runCatching { DocumentFile.fromSingleUri(context, Uri.parse(page.localPath))?.delete() }
        }
        dao.deleteDownloadedPages(gid)
        dao.deleteDownload(gid)
        File(downloadsRoot(), gid.toString()).deleteRecursively()
        settingsRepository.customDownloadFolder.value?.let { raw ->
            runCatching {
                DocumentFile.fromTreeUri(context, Uri.parse(raw))?.findFile(gid.toString())?.delete()
            }
        }
        // Remove também o diretório legado, usado pelas versões anteriores.
        File(File(context.filesDir, "downloads"), gid.toString()).deleteRecursively()
    }

    /**
     * Diretório de downloads do app. Não precisa de READ/WRITE_EXTERNAL_STORAGE:
     * getExternalFilesDir() aponta para um diretório privado do app no armazenamento
     * externo. Se o armazenamento externo não estiver montado, usamos filesDir.
     */
    private fun downloadsRoot(): File {
        val external = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        val base = if (external != null && (external.exists() || external.mkdirs()) && external.canWrite()) {
            external
        } else {
            context.filesDir
        }
        return File(base, "downloads")
    }

    data class DownloadOutput(val localPath: String, val stream: OutputStream)

    fun isDownloadedPageAvailable(path: String): Boolean {
        if (path.startsWith("content://")) {
            return runCatching {
                val file = DocumentFile.fromSingleUri(context, Uri.parse(path))
                file?.exists() == true && (file.length() > 0L || context.contentResolver.openInputStream(Uri.parse(path))?.use { it.read() >= 0 } == true)
            }.getOrDefault(false)
        }
        val file = File(path)
        return file.exists() && file.length() > 0L
    }

    fun openDownloadOutput(gid: Long, pageNumber: Int, extension: String): DownloadOutput {
        val name = "page_${pageNumber.toString().padStart(4, '0')}.$extension"
        val treeUri = settingsRepository.customDownloadFolder.value?.let(Uri::parse)
        if (treeUri != null) {
            val tree = DocumentFile.fromTreeUri(context, treeUri)
                ?: throw IllegalStateException("A pasta personalizada não está mais disponível")
            val galleryDir = tree.findFile(gid.toString()) ?: tree.createDirectory(gid.toString())
                ?: throw IllegalStateException("Não foi possível criar a pasta da galeria")
            galleryDir.findFile(name)?.delete()
            val target = galleryDir.createFile("image/$extension", name)
                ?: throw IllegalStateException("Não foi possível criar o arquivo da página")
            val stream = context.contentResolver.openOutputStream(target.uri, "wt")
                ?: throw IllegalStateException("Não foi possível abrir o arquivo de destino")
            return DownloadOutput(target.uri.toString(), stream)
        }

        val dir = getGalleryDownloadDir(gid)
        val target = File(dir, name)
        return DownloadOutput(target.absolutePath, target.outputStream())
    }

    fun getGalleryDownloadDir(gid: Long): File {
        val dir = File(downloadsRoot(), gid.toString())
        if (!dir.exists() && !dir.mkdirs() && !dir.exists()) {
            throw IllegalStateException("Não foi possível criar o diretório de download da galeria $gid")
        }
        return dir
    }

    /**
     * Reescreve a existência dos arquivos já baixados após a mudança para
     * getExternalFilesDir(PICTURES): Copia/move o arquivo legado para o novo
     * diretório e atualiza o localPath gravado no Room.
     */
    suspend fun migrateLegacyDownloadFiles() = withContext(Dispatchers.IO) {
        val legacyRoot = File(context.filesDir, "downloads")
        val newRoot = downloadsRoot()
        for (page in dao.getAllDownloadedPages()) {
            val current = File(page.localPath)
            if (current.exists() && current.length() > 0L) continue

            val fileName = current.name
            if (fileName.isBlank()) continue
            val legacy = File(File(legacyRoot, page.gid.toString()), fileName)
            if (!legacy.exists() || legacy.length() <= 0L) continue

            val targetDir = File(newRoot, page.gid.toString())
            if (!targetDir.exists() && !targetDir.mkdirs() && !targetDir.exists()) continue
            val target = File(targetDir, fileName)
            if (!target.exists()) {
                if (!legacy.renameTo(target)) {
                    legacy.copyTo(target, overwrite = true)
                }
            }
            if (legacy.exists()) legacy.delete()
            dao.updatePageLocalPath(page.gid, page.pageNumber, target.absolutePath)
        }
        legacyRoot.listFiles()
            ?.filter { it.isDirectory && it.listFiles().isNullOrEmpty() }
            ?.forEach { it.delete() }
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
        language = language,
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
