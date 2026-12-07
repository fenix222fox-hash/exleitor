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
import java.util.UUID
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

    suspend fun toggleFavorite(detail: GalleryDetail): Boolean =
        dao.toggleFavoriteAtomically(detail.toEntity(), System.currentTimeMillis())

    suspend fun saveProgress(detail: GalleryDetail, page: Int) {
        dao.saveProgressAtomically(detail.toEntity(), page, System.currentTimeMillis())
    }

    suspend fun saveProgress(summary: GallerySummary, page: Int) {
        dao.saveProgressAtomically(summary.toEntity(), page, System.currentTimeMillis())
    }

    suspend fun updateProgressOnly(gid: Long, page: Int) {
        dao.updateReadingProgress(gid, page, System.currentTimeMillis())
    }

    suspend fun removeFavorite(gid: Long) {
        dao.updateFavorite(gid, false, 0L)
        dao.deleteGalleryIfUnreferenced(gid)
    }

    suspend fun removeFromHistory(gid: Long) {
        dao.clearReadingHistory(gid)
        dao.deleteGalleryIfUnreferenced(gid)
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

    suspend fun downloadedBytesForGallery(gid: Long): Long = withContext(Dispatchers.IO) {
        dao.getDownloadedPages(gid).sumOf { page ->
            if (page.localPath.startsWith("content://")) runCatching {
                DocumentFile.fromSingleUri(context, Uri.parse(page.localPath))?.length()?.coerceAtLeast(0L) ?: 0L
            }.getOrDefault(0L) else File(page.localPath).length().coerceAtLeast(0L)
        }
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
        val failures = mutableListOf<String>()
        // Apaga arquivos de pasta personalizada (SAF), coletando falhas sem abortar.
        dao.getDownloadedPages(gid).filter { it.localPath.startsWith("content://") }.forEach { page ->
            val file = DocumentFile.fromSingleUri(context, Uri.parse(page.localPath))
            if (file?.exists() == true && !file.delete()) {
                failures.add("Não foi possível remover '${page.localPath}' da pasta personalizada")
            }
        }
        // Apaga pasta interna do download, coletando falha sem abortar.
        val internalDir = File(downloadsRoot(), gid.toString())
        if (internalDir.exists() && !internalDir.deleteRecursively()) {
            failures.add("Não foi possível remover a pasta interna do download $gid")
        }
        // Remove os registros do Room mesmo se houver falhas de arquivo, para não deixar órfãos no banco.
        dao.deleteDownloadRecordsAtomically(gid)
        // Pasta personalizada (SAF) do usuário.
        settingsRepository.customDownloadFolder.value?.let { raw ->
            runCatching {
                val galleryDir = DocumentFile.fromTreeUri(context, Uri.parse(raw))?.findFile(gid.toString())
                if (galleryDir?.exists() == true && !galleryDir.delete()) {
                    failures.add("Não foi possível remover a pasta personalizada da galeria $gid")
                }
            }
        }
        // Remove também o diretório legado, usado pelas versões anteriores.
        File(File(context.filesDir, "downloads"), gid.toString()).deleteRecursively()
        if (failures.isNotEmpty()) {
            throw IllegalStateException(failures.joinToString("; "))
        }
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

    data class DownloadOutput(
        val tempPath: String,
        val finalPath: String,
        val stream: OutputStream,
        val treeUri: String? = null,
        val galleryDirectory: String? = null,
        val tempName: String? = null,
        val finalName: String? = null
    )

    fun isDownloadedPageAvailable(path: String): Boolean {
        if (path.startsWith("content://")) {
            return runCatching {
                val file = DocumentFile.fromSingleUri(context, Uri.parse(path))
                file?.exists() == true && (file.length() > 0L || file.length() < 0L &&
                    context.contentResolver.openInputStream(file.uri)?.use { it.read() >= 0 } == true)
            }.getOrDefault(false)
        }
        val file = File(path)
        return file.exists() && file.length() > 0L
    }

    fun openDownloadOutput(gid: Long, pageNumber: Int, extension: String): DownloadOutput {
        val name = "page_${pageNumber.toString().padStart(4, '0')}.$extension"
        val id = UUID.randomUUID().toString()
        val treeUri = settingsRepository.customDownloadFolder.value?.let(Uri::parse)
        if (treeUri != null) {
            val tree = DocumentFile.fromTreeUri(context, treeUri)
                ?: throw IllegalStateException("A pasta personalizada não está mais disponível")
            val galleryDir = tree.findFile(gid.toString()) ?: tree.createDirectory(gid.toString())
                ?: throw IllegalStateException("Não foi possível criar a pasta da galeria")
            val tempName = ".$name.$id.part"
            val temp = galleryDir.createFile("application/octet-stream", tempName)
                ?: throw IllegalStateException("Não foi possível criar o arquivo temporário")
            val stream = context.contentResolver.openOutputStream(temp.uri, "wt")
                ?: throw IllegalStateException("Não foi possível abrir o arquivo temporário")
            return DownloadOutput(temp.uri.toString(), "", stream, treeUri.toString(), gid.toString(), tempName, name)
        }

        val dir = getGalleryDownloadDir(gid)
        val target = File(dir, name)
        val temp = File(dir, ".$name.$id.part")
        return DownloadOutput(temp.absolutePath, target.absolutePath, temp.outputStream())
    }

    fun finishDownloadOutput(output: DownloadOutput): String {
        if (output.treeUri == null) {
            val temp = File(output.tempPath)
            val target = File(output.finalPath)
            if (!temp.exists() || temp.length() <= 0L) throw IllegalStateException("Arquivo de download vazio")
            val backup = File(target.parentFile, ".${target.name}.${UUID.randomUUID()}.backup")
            if (target.exists() && !target.renameTo(backup)) throw IllegalStateException("Não foi possível preservar o download anterior")
            if (!temp.renameTo(target)) {
                if (backup.exists()) backup.renameTo(target)
                throw IllegalStateException("Não foi possível concluir o arquivo baixado")
            }
            backup.delete()
            return target.absolutePath
        }

        val tree = DocumentFile.fromTreeUri(context, Uri.parse(output.treeUri))
            ?: throw IllegalStateException("A pasta personalizada não está mais disponível")
        val dir = tree.findFile(output.galleryDirectory.orEmpty())
            ?: throw IllegalStateException("A pasta da galeria não está mais disponível")
        val temp = dir.findFile(output.tempName.orEmpty())
            ?: throw IllegalStateException("Arquivo temporário não encontrado")
        if (temp.length() <= 0L) throw IllegalStateException("Arquivo de download vazio")
        val finalName = output.finalName.orEmpty()
        val backupName = ".$finalName.${UUID.randomUUID()}.backup"
        val existing = dir.findFile(finalName)
        if (existing != null && !existing.renameTo(backupName)) throw IllegalStateException("Não foi possível preservar o download anterior")
        if (!temp.renameTo(finalName)) {
            existing?.let { dir.findFile(backupName)?.renameTo(finalName) }
            throw IllegalStateException("Não foi possível concluir o arquivo baixado")
        }
        dir.findFile(backupName)?.delete()
        return dir.findFile(finalName)?.uri?.toString() ?: throw IllegalStateException("Arquivo final não encontrado")
    }

    fun discardDownloadOutput(output: DownloadOutput) {
        runCatching {
            if (output.tempPath.startsWith("content://")) {
                DocumentFile.fromSingleUri(context, Uri.parse(output.tempPath))?.delete()
            } else File(output.tempPath).delete()
        }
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
            if (!target.exists() || target.length() != legacy.length()) {
                val temp = File(targetDir, ".${fileName}.${UUID.randomUUID()}.migrating")
                try {
                    legacy.copyTo(temp, overwrite = true)
                    if (temp.length() != legacy.length() || temp.length() <= 0L) {
                        throw IllegalStateException("Cópia incompleta do arquivo legado")
                    }
                    if (target.exists() && !target.delete()) throw IllegalStateException("Não foi possível substituir o arquivo migrado")
                    if (!temp.renameTo(target)) throw IllegalStateException("Não foi possível finalizar a migração do arquivo")
                } finally {
                    temp.delete()
                }
            }
            if (target.length() != legacy.length() || target.length() <= 0L) continue
            dao.updatePageLocalPath(page.gid, page.pageNumber, target.absolutePath)
            legacy.delete()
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
        sourceSite = runCatching { SourceSite.valueOf(sourceSite) }.getOrDefault(SourceSite.E_HENTAI),
        subtitle = subtitle,
        fileSize = fileSize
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

    private fun DownloadEntity.toDomain(): DownloadedGallery = DownloadedGallery(
        gid = gid,
        token = token,
        title = title,
        coverUrl = coverUrl,
        category = runCatching { EhCategory.valueOf(category) }.getOrDefault(EhCategory.MISC),
        pageCount = pageCount,
        downloadedPages = downloadedPages,
        status = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.UNKNOWN),
        errorMessage = errorMessage,
        updatedAt = updatedAt,
        sourceSite = runCatching { SourceSite.valueOf(sourceSite) }.getOrDefault(SourceSite.E_HENTAI)
    )
}
