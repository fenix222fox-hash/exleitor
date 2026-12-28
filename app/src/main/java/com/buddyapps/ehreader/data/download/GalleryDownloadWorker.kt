package com.buddyapps.ehreader.data.download

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.buddyapps.ehreader.data.local.DownloadedPageEntity
import com.buddyapps.ehreader.data.diagnostics.DiagnosticLogger
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOperation
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOutcome
import com.buddyapps.ehreader.data.diagnostics.toDiagnosticOutcome
import com.buddyapps.ehreader.data.local.LibraryDao
import com.buddyapps.ehreader.data.network.RequestCoordinator
import com.buddyapps.ehreader.data.repository.LibraryRepository
import com.buddyapps.ehreader.data.source.EHentaiSource
import com.buddyapps.ehreader.domain.model.DownloadStatus
import com.buddyapps.ehreader.domain.model.SourceException
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.source.HentaiSource
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlin.math.ceil

@HiltWorker
class GalleryDownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val hentaiSource: HentaiSource,
    private val libraryDao: LibraryDao,
    private val libraryRepository: LibraryRepository,
    private val okHttpClient: OkHttpClient,
    private val notificationHelper: DownloadNotificationHelper,
    private val diagnostics: DiagnosticLogger
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val gid = inputData.getLong(KEY_GID, -1L)
        val token = inputData.getString(KEY_TOKEN).orEmpty()
        if (gid <= 0L || token.isBlank()) return Result.failure()
        val record = libraryDao.getDownload(gid) ?: return Result.success()
        val title = record.title.ifBlank { inputData.getString(KEY_TITLE).orEmpty() }
        // O download continua no site onde foi criado, mesmo se a configuração mudar.
        val recordSite = runCatching { SourceSite.valueOf(record.sourceSite) }.getOrDefault(SourceSite.E_HENTAI)
        try {
            setForeground(notificationHelper.createForegroundInfo(gid, title, record.downloadedPages, record.pageCount))
        } catch (error: Exception) {
            // No Android 12+ o sistema pode negar o foreground quando o app está em segundo plano.
            // Não aborta o download: continua sem notificação de progresso parcial.
            diagnostics.record(DiagnosticOperation.DOWNLOAD, DiagnosticOutcome.ERROR)
        }
        diagnostics.record(DiagnosticOperation.DOWNLOAD, DiagnosticOutcome.START)
        libraryDao.updateDownloadStatus(gid, DownloadStatus.DOWNLOADING.name, null, System.currentTimeMillis())
        var verifiedTotal = record.pageCount
        return try {
            val detail = hentaiSource.gallery(gid, token, recordSite)
            if (detail.pageCount > 0) verifiedTotal = detail.pageCount
            val existingPages = libraryDao.getDownloadedPages(gid)
                .filter { libraryRepository.isDownloadedPageAvailable(it.localPath) }
                .associateBy { it.pageNumber }
            var completedCount = existingPages.size
            var failedPages = 0
            val maxChunks = if (verifiedTotal > 0) ceil(verifiedTotal / EHentaiSource.PAGE_CHUNK_SIZE.toDouble()).toInt() else MAX_UNKNOWN_CHUNKS
            var chunkIndex = 0
            var reachedEnd = false
            while (chunkIndex < maxChunks) {
                if (isStopped) {
                    handleCancellationOrPause(gid)
                    return Result.success()
                }
                val chunk = hentaiSource.pages(gid, token, chunkIndex, recordSite)
                if (chunk.totalPages > 0) verifiedTotal = maxOf(verifiedTotal, chunk.totalPages)
                if (chunk.pages.isEmpty()) {
                    reachedEnd = true
                    break
                }
                for (page in chunk.pages) {
                    if (isStopped) {
                        handleCancellationOrPause(gid)
                        return Result.success()
                    }
                    if (verifiedTotal > 0 && page.pageNumber > verifiedTotal) {
                        // Página "fantasma" além do total conhecido: ignora sem contar como falha.
                        continue
                    }
                    if (existingPages.containsKey(page.pageNumber)) continue
                    try {
                        val resolved = hentaiSource.resolvePageImage(page, preferOriginal = false, site = recordSite)
                        val imageUrl = resolved.resolvedImageUrl
                        if (imageUrl.isNullOrBlank()) {
                            failedPages++
                            continue
                        }
                        val localPath = downloadImageToStorage(imageUrl, page.viewerUrl, gid, page.pageNumber)
                        libraryDao.upsertDownloadedPage(
                            DownloadedPageEntity(gid, page.pageNumber, localPath, page.viewerUrl, page.imageToken)
                        )
                        completedCount++
                        libraryDao.updateDownloadProgress(gid, completedCount, verifiedTotal, System.currentTimeMillis())
                        runCatching {
                            setForeground(notificationHelper.createForegroundInfo(gid, detail.title, completedCount, verifiedTotal))
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (pageError: SourceException) {
                        when (pageError.error) {
                            is com.buddyapps.ehreader.domain.model.SourceError.Unknown -> {
                                failedPages++
                                diagnostics.record(DiagnosticOperation.DOWNLOAD, DiagnosticOutcome.ERROR)
                            }
                            else -> throw pageError
                        }
                    }
                }
                if (!chunk.hasMore) {
                    reachedEnd = true
                    break
                }
                chunkIndex++
            }
            if (isStopped) {
                handleCancellationOrPause(gid)
                return Result.success()
            }
            val finishedAllPages = if (verifiedTotal > 0) completedCount >= verifiedTotal else reachedEnd
            if (failedPages > 0 || !finishedAllPages) {
                val message = if (failedPages > 0) "$failedPages página(s) não puderam ser resolvidas" else "Download incompleto: $completedCount de $verifiedTotal páginas"
                libraryDao.updateDownloadStatus(gid, DownloadStatus.FAILED.name, message, System.currentTimeMillis())
                notificationHelper.notifyCompletion(gid, detail.title, success = false)
                diagnostics.record(DiagnosticOperation.DOWNLOAD, DiagnosticOutcome.ERROR)
                return Result.failure()
            }
            libraryDao.updateDownloadProgress(gid, completedCount, verifiedTotal, System.currentTimeMillis())
            libraryDao.updateDownloadStatus(gid, DownloadStatus.COMPLETED.name, null, System.currentTimeMillis())
            notificationHelper.notifyCompletion(gid, detail.title, success = true)
            diagnostics.record(DiagnosticOperation.DOWNLOAD, DiagnosticOutcome.SUCCESS)
            Result.success()
        } catch (e: SourceException) {
            diagnostics.record(DiagnosticOperation.DOWNLOAD, e.error.toDiagnosticOutcome())
            if (isStopped) {
                handleCancellationOrPause(gid)
                Result.success()
            } else if (e.isTransient()) {
                libraryDao.updateDownloadStatus(gid, DownloadStatus.QUEUED.name, e.message, System.currentTimeMillis())
                Result.retry()
            } else {
                libraryDao.updateDownloadStatus(gid, DownloadStatus.FAILED.name, e.message, System.currentTimeMillis())
                notificationHelper.notifyCompletion(gid, title, success = false)
                Result.failure()
            }
        } catch (e: IOException) {
            diagnostics.record(DiagnosticOperation.DOWNLOAD, DiagnosticOutcome.OFFLINE)
            if (isStopped) {
                handleCancellationOrPause(gid)
                Result.success()
            } else {
                libraryDao.updateDownloadStatus(gid, DownloadStatus.QUEUED.name, e.message, System.currentTimeMillis())
                Result.retry()
            }
        } catch (e: CancellationException) {
            handleCancellationOrPause(gid)
            throw e
        } catch (e: Exception) {
            diagnostics.record(DiagnosticOperation.DOWNLOAD, DiagnosticOutcome.ERROR)
            if (isStopped) {
                handleCancellationOrPause(gid)
                Result.success()
            } else {
                libraryDao.updateDownloadStatus(gid, DownloadStatus.FAILED.name, e.message, System.currentTimeMillis())
                notificationHelper.notifyCompletion(gid, title, success = false)
                Result.failure()
            }
        }
    }

    private fun SourceException.isTransient(): Boolean = when (val sourceError = error) {
        is com.buddyapps.ehreader.domain.model.SourceError.Offline,
        is com.buddyapps.ehreader.domain.model.SourceError.Timeout,
        is com.buddyapps.ehreader.domain.model.SourceError.RateLimited -> true
        is com.buddyapps.ehreader.domain.model.SourceError.ServiceUnavailable -> sourceError.code in setOf(500, 502, 503, 504)
        else -> false
    }

    private suspend fun handleCancellationOrPause(gid: Long) {
        val current = libraryDao.getDownload(gid) ?: return
        // QUEUED significa que uma retomada já pediu um worker novo; não voltar para PAUSED.
        if (current.status == DownloadStatus.DOWNLOADING.name || current.status == DownloadStatus.PAUSED.name) {
            libraryDao.setDownloadStatusIfActive(gid, DownloadStatus.PAUSED.name, null, System.currentTimeMillis())
        }
    }

    /** Sinaliza que o parcial não serve mais e a página deve recomeçar sem Range. */
    private class RetryWithoutRangeException : Exception()

    private suspend fun downloadImageToStorage(
        url: String,
        referer: String,
        gid: Long,
        pageNumber: Int
    ): String = withContext(Dispatchers.IO) {
        var partial = libraryRepository.findPartialDownload(gid, pageNumber)
        var retriedWithoutRange = false
        while (true) {
            try {
                return@withContext downloadImageAttempt(url, referer, gid, pageNumber, partial)
            } catch (retry: RetryWithoutRangeException) {
                // 416, Content-Range inválido ou formato mudou: descarta o
                // parcial e tenta de novo do zero, no máximo uma vez, para não
                // loopar indefinidamente em respostas 206 incompatíveis.
                if (retriedWithoutRange) {
                    throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.Unknown("Não foi possível baixar a página $pageNumber: resposta 206 incompatível repetida"))
                }
                retriedWithoutRange = true
                partial?.let { libraryRepository.discardPartialDownload(it) }
                partial = null
            }
        }
        throw IllegalStateException("unreachable")
    }

    private fun downloadImageAttempt(
        url: String,
        referer: String,
        gid: Long,
        pageNumber: Int,
        partial: LibraryRepository.PartialDownload?
    ): String {
        val existingLength = partial?.length ?: 0L
        val requestBuilder = Request.Builder().url(url)
            .header("User-Agent", RequestCoordinator.REALISTIC_USER_AGENT)
            .header("Referer", referer)
        if (existingLength > 0L) {
            requestBuilder.header("Range", "bytes=$existingLength-")
        }
        okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
            when (response.code) {
                200, 206 -> { /* OK ou conteúdo parcial */ }
                416 -> {
                    if (partial != null) throw RetryWithoutRangeException()
                    throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.Unknown("Range não satisfatível para página $pageNumber"))
                }
                401 -> throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.AuthRequired, "HTTP 401 ao baixar página $pageNumber")
                403 -> throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.Blocked("HTTP 403 ao baixar página $pageNumber"))
                404, 410 -> throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.Unknown("Página $pageNumber não encontrada (HTTP ${response.code})"))
                429 -> throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.RateLimited(response.header("Retry-After")?.toIntOrNull() ?: 30, "HTTP 429 ao baixar página $pageNumber"))
                500, 502, 503, 504 -> throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.ServiceUnavailable(response.code))
            }
            if (!response.isSuccessful) throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.Unknown("HTTP ${response.code} ao baixar página $pageNumber"))

            // Append só com 206 confirmado e Content-Range começando
            // exatamente onde o parcial parou. Qualquer outra coisa com
            // parcial presente invalida a retomada.
            val append = when {
                response.code == 206 && partial != null &&
                    parseContentRangeStart(response.header("Content-Range")) == existingLength -> true
                response.code == 206 -> throw RetryWithoutRangeException()
                else -> false
            }
            val startLength = if (append) existingLength else 0L

            val body = response.body ?: throw IOException("Corpo vazio ao baixar página $pageNumber")

            // Um 206 com Content-Range que declara um total maior que os bytes
            // recebidos + offset indica conteúdo incompleto: não finaliza o
            // output como se a página estivesse completa; recomeça do offset
            // correto (limitado a uma retomada sem Range em downloadImageToStorage).
            val contentRangeTotal = parseContentRangeTotal(response.header("Content-Range"))
            val bodyLength = body.contentLength()
            if (response.code == 206 && partial != null && contentRangeTotal != null &&
                bodyLength >= 0 && startLength + bodyLength < contentRangeTotal) {
                throw RetryWithoutRangeException()
            }
            if (body.contentLength() > 0 && startLength + body.contentLength() > MAX_IMAGE_BYTES) {
                throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.Unknown("Imagem excede o limite de tamanho"))
            }
            val contentType = response.header("Content-Type").orEmpty().substringBefore(';').trim().lowercase()
            if (contentType.startsWith("text/")) throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.Unknown("O servidor retornou uma página de erro em vez de uma imagem"))
            val ext = when {
                contentType.contains("png") -> "png"
                contentType.contains("webp") -> "webp"
                contentType.contains("gif") -> "gif"
                contentType.contains("jpeg") || contentType.contains("jpg") -> "jpg"
                contentType.isBlank() || contentType == "application/octet-stream" -> "jpg"
                else -> throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.Unknown("Tipo de arquivo inesperado: $contentType"))
            }
            if (append && partial != null && ext != partial.extension) throw RetryWithoutRangeException()

            val output = when {
                partial != null && (append || ext == partial.extension) ->
                    libraryRepository.openPartialDownloadOutput(partial, append)
                partial != null -> {
                    // Servidor ignorou o Range e o formato mudou: o parcial
                    // antigo não serve nem como arquivo final.
                    libraryRepository.discardPartialDownload(partial)
                    libraryRepository.openDownloadOutput(gid, pageNumber, ext)
                }
                else -> libraryRepository.openDownloadOutput(gid, pageNumber, ext)
            }
            var discardOnError = false
            try {
                val input = java.io.BufferedInputStream(body.byteStream())
                if (startLength == 0L) {
                    input.mark(512)
                    val prefix = ByteArray(128)
                    val prefixLength = input.read(prefix).coerceAtLeast(0)
                    input.reset()
                    val prefixText = prefix.copyOf(prefixLength).toString(Charsets.UTF_8).trimStart().lowercase()
                    if (prefixText.startsWith("<!doctype html") || prefixText.startsWith("<html") || prefixText.startsWith("<head")) {
                        discardOnError = true
                        throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.Unknown("O servidor retornou HTML em vez de uma imagem"))
                    }
                }
                input.use { source -> output.stream.use { target ->
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    var total = startLength
                    while (true) {
                        if (isStopped) throw CancellationException("Download interrompido")
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_IMAGE_BYTES) {
                            discardOnError = true
                            throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.Unknown("Imagem excede o limite de tamanho"))
                        }
                        target.write(buffer, 0, count)
                    }
                    target.flush()
                } }
                if (isStopped) throw CancellationException("Download interrompido")
                return libraryRepository.finishDownloadOutput(output)
            } catch (error: Exception) {
                // Conteúdo inválido descarta o temp. Erro transitório ou
                // cancelamento preserva o .part local para retomar depois;
                // temp em pasta personalizada (SAF) não é retomável, descarta.
                if (discardOnError || output.treeUri != null) {
                    libraryRepository.discardDownloadOutput(output)
                }
                throw error
            }
        }
    }

    companion object {
        private const val MAX_UNKNOWN_CHUNKS = 500
        private const val MAX_IMAGE_BYTES = 150L * 1024L * 1024L
        private const val COPY_BUFFER_BYTES = 64 * 1024
        const val KEY_GID = "gid"
        const val KEY_TOKEN = "token"
        const val KEY_TITLE = "title"

        fun uniqueWorkName(gid: Long): String = "download_gallery_$gid"

        /** Extrai o início de um header Content-Range ("bytes 123-456/789"). */
        internal fun parseContentRangeStart(header: String?): Long? {
            val value = header?.trim()?.lowercase() ?: return null
            if (!value.startsWith("bytes ")) return null
            return value.removePrefix("bytes ").substringBefore('-').trim().toLongOrNull()
        }

        /** Extrai o total declarado de um header Content-Range ("bytes 123-456/789"). */
        internal fun parseContentRangeTotal(header: String?): Long? {
            val value = header?.trim()?.lowercase() ?: return null
            if (!value.startsWith("bytes ")) return null
            return value.substringAfter('/').trim().toLongOrNull()
        }
    }
}
