package com.buddyapps.ehreader.ui.reader

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.data.diagnostics.DiagnosticLogger
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOperation
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOutcome
import com.buddyapps.ehreader.data.diagnostics.DiagnosticDetail
import com.buddyapps.ehreader.data.diagnostics.toDiagnosticOutcome
import com.buddyapps.ehreader.data.source.EHentaiSource
import com.buddyapps.ehreader.data.repository.LibraryRepository
import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.domain.model.GalleryPage
import com.buddyapps.ehreader.domain.model.ReadingMode
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceException
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.model.UiState
import com.buddyapps.ehreader.domain.source.HentaiSource
import com.buddyapps.ehreader.ui.common.RateLimitController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

data class ReaderUiState(
    val pages: List<GalleryPage> = emptyList(),
    val state: UiState<List<GalleryPage>> = UiState.Loading,
    val currentPage: Int = 1,
    val totalPages: Int = 0,
    val readingMode: ReadingMode = ReadingMode.HORIZONTAL,
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val imageResolveErrors: Set<Int> = emptySet()
)

@HiltViewModel
class ReaderViewModel @Inject constructor(
    private val source: HentaiSource,
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
    private val authRepository: com.buddyapps.ehreader.data.network.AuthRepository,
    private val diagnostics: DiagnosticLogger,
    @com.buddyapps.ehreader.di.ImageHttpClient private val imageClient: okhttp3.OkHttpClient,
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private var gid: Long = savedStateHandle.get<Long>("gid") ?: -1L
    private var token: String = savedStateHandle.get<String>("token") ?: ""
    private var startPage: Int = savedStateHandle.get<Int>("startPage") ?: 1
    var galleryTitle: String = savedStateHandle.get<String>("title").orEmpty()
        private set
    private var knownPageCount: Int = savedStateHandle.get<Int>("pageCount") ?: 0
    private var offlineOnly: Boolean = savedStateHandle.get<Boolean>("offlineOnly") ?: false
    private var currentSite: SourceSite = runCatching { SourceSite.valueOf(savedStateHandle.get<String>("sourceSite") ?: "E_HENTAI") }.getOrDefault(SourceSite.E_HENTAI)
    private var bound = gid > 0L && token.isNotBlank()

    private val _uiState = MutableStateFlow(
        ReaderUiState(
            currentPage = startPage.coerceAtLeast(1),
            totalPages = knownPageCount,
            readingMode = settings.settings.value.readingMode
        )
    )
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()
    val appSettings = settings.settings

    private val loadedPages = linkedMapOf<Int, GalleryPage>()
    private val loadedChunks = mutableSetOf<Int>()
    private val resolvingPages = mutableSetOf<Int>()
    private val resolveJobs = mutableMapOf<Int, Job>()
    private val resolveMutex = Mutex()
    private var bindGeneration = 0
    private var hasMore = true
    private var failedChunkIndex: Int? = null
    private var chunkJob: Job? = null
    private var pendingChunkIndex: Int? = null
    private var progressJob: Job? = null
    private val progressScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val rateLimit = RateLimitController(
        scope = viewModelScope,
        onCountdown = ::setCountdown,
        onRetry = { retry() }
    )

    init {
        if (bound) startReading()
    }

    fun bind(
        gid: Long,
        token: String,
        title: String,
        startPage: Int,
        pageCount: Int,
        sourceSite: SourceSite,
        offlineOnly: Boolean
    ) {
        if (bound && this.gid == gid && this.token == token && this.offlineOnly == offlineOnly) return
        this.gid = gid
        this.token = token
        this.galleryTitle = title
        this.startPage = startPage
        this.knownPageCount = pageCount
        this.currentSite = com.buddyapps.ehreader.data.network.ImageRefererPolicy.siteForLoggedOutRoute(
            sourceSite,
            authRepository.loginStatus.value.isLoggedIn
        )
        this.offlineOnly = offlineOnly
        bound = gid > 0L && token.isNotBlank()
        bindGeneration++
        resolveJobs.values.forEach { it.cancel() }
        resolveJobs.clear()
        loadedPages.clear()
        loadedChunks.clear()
        resolvingPages.clear()
        hasMore = true
        failedChunkIndex = null
        chunkJob?.cancel()
        pendingChunkIndex = null
        if (bound) startReading()
    }

    private fun startReading() {
        viewModelScope.launch {
            val offline = runCatching { library.getOfflinePages(gid) }.getOrDefault(emptyList())
            offline.forEach { loadedPages[it.pageNumber] = it }
            val savedPage = runCatching { library.getLastReadPage(gid) }.getOrDefault(startPage)
            val restoredPage = if (startPage > 1) startPage else savedPage.coerceAtLeast(1)
            val offlineComplete = knownPageCount > 0 &&
                (1..knownPageCount).all(loadedPages::containsKey)
            hasMore = !offlineComplete && !offlineOnly

            _uiState.value = _uiState.value.copy(
                currentPage = restoredPage,
                totalPages = maxOf(knownPageCount, offline.size),
                readingMode = settings.settings.value.readingMode,
                pages = sortedPages(),
                state = if (offlineOnly && knownPageCount > offline.size) {
                    UiState.Error(SourceError.Unknown(context.getString(R.string.reader_offline_pages_missing)))
                } else if (offlineComplete || offlineOnly && offline.isNotEmpty()) UiState.Success(sortedPages()) else if (offlineOnly) UiState.Empty else UiState.Loading,
                endReached = offlineComplete || offlineOnly
            )
            if (!offlineComplete && !offlineOnly) loadChunk(0)
        }
    }

    fun retry() {
        rateLimit.cancel()
        if (offlineOnly && loadedPages.isEmpty()) {
            // Modo apenas-offline sem arquivos locais: não há trabalho remoto a
            // iniciar (hasMore é false). Publicar Loading sem iniciar nada
            // deixaria a tela presa em carregamento infinito.
            return
        }
        val chunkIndex = failedChunkIndex
            ?: ((_uiState.value.currentPage - 1).coerceAtLeast(0) / EHentaiSource.PAGE_CHUNK_SIZE)
        _uiState.value = _uiState.value.copy(
            state = if (loadedPages.isEmpty()) UiState.Loading else UiState.Success(sortedPages())
        )
        loadChunk(chunkIndex)
    }

    fun onPageChanged(page: Int) {
        val safePage = page.coerceAtLeast(1)
        _uiState.value = _uiState.value.copy(currentPage = safePage)

        progressJob?.cancel()
        val galleryId = gid
        progressJob = progressScope.launch {
            withContext(NonCancellable) {
                runCatching { library.updateProgressOnly(galleryId, safePage) }
            }
        }

        requestPagesAroundCurrent(safePage)
        loadedPages.values
            .filter { it.pageNumber in safePage..(safePage + RESOLVE_AHEAD_PAGES) }
            .forEach(::resolveIfNeeded)
    }

    fun ensurePageAvailable(page: Int) {
        requestPagesAroundCurrent(page.coerceAtLeast(1))
    }

    fun resolveIfNeeded(page: GalleryPage, forceRetry: Boolean = false) {
        if (!forceRetry && (!page.resolvedImageUrl.isNullOrBlank() || !page.localFilePath.isNullOrBlank())) return
        if (page.pageNumber in resolvingPages) return
        resolvingPages += page.pageNumber
        val generation = bindGeneration
        val galleryId = gid
        val galleryToken = token
        val site = currentSite
        resolveJobs[page.pageNumber] = viewModelScope.launch {
            try {
                diagnostics.record(DiagnosticOperation.IMAGE_RESOLVE, DiagnosticOutcome.START)
                val resolved = source.resolvePageImage(page, site = site)
                if (generation != bindGeneration || galleryId != gid || galleryToken != token) return@launch
                diagnostics.record(DiagnosticOperation.IMAGE_RESOLVE, DiagnosticOutcome.SUCCESS)
                resolveMutex.withLock {
                    if (generation != bindGeneration) return@withLock
                    loadedPages[page.pageNumber] = resolved
                    _uiState.value = _uiState.value.copy(imageResolveErrors = _uiState.value.imageResolveErrors - page.pageNumber)
                    publishPages()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SourceException) {
                if (generation != bindGeneration) return@launch
                diagnostics.record(DiagnosticOperation.IMAGE_RESOLVE, e.error.toDiagnosticOutcome())
                resolveMutex.withLock {
                    if (generation != bindGeneration) return@withLock
                    _uiState.value = _uiState.value.copy(imageResolveErrors = _uiState.value.imageResolveErrors + page.pageNumber)
                }
            } catch (_: Exception) {
                if (generation != bindGeneration) return@launch
                diagnostics.record(DiagnosticOperation.IMAGE_RESOLVE, DiagnosticOutcome.ERROR)
                resolveMutex.withLock {
                    if (generation != bindGeneration) return@withLock
                    _uiState.value = _uiState.value.copy(imageResolveErrors = _uiState.value.imageResolveErrors + page.pageNumber)
                }
            } finally {
                if (generation == bindGeneration) {
                    resolvingPages -= page.pageNumber
                    resolveJobs.remove(page.pageNumber)
                }
            }
        }
    }

    fun retryResolve(page: GalleryPage) {
        _uiState.value = _uiState.value.copy(imageResolveErrors = _uiState.value.imageResolveErrors - page.pageNumber)
        resolveIfNeeded(page, forceRetry = true)
    }

    fun setReaderBrightness(value: Float) = settings.updateReaderBrightness(value)
    fun setImageSaturation(value: Float) = settings.updateImageSaturation(value)
    fun setImageContrast(value: Float) = settings.updateImageContrast(value)
    fun setAutoScrollSeconds(value: Int) = settings.updateAutoScrollSeconds(value)

    fun setReadingMode(mode: ReadingMode) {
        settings.updateReadingMode(mode)
        _uiState.value = _uiState.value.copy(readingMode = mode)
        requestPagesAroundCurrent(_uiState.value.currentPage)
    }

    private fun requestPagesAroundCurrent(page: Int) {
        val current = page.coerceAtLeast(1).let { requested ->
            val total = _uiState.value.totalPages
            if (total > 0) requested.coerceAtMost(total) else requested
        }
        val targetChunk = (current - 1) / EHentaiSource.PAGE_CHUNK_SIZE
        val loadedEnd = loadedPages.keys.maxOrNull() ?: 0

        if (targetChunk !in loadedChunks) {
            val nextSequentialChunk = (loadedChunks.maxOrNull() ?: -1) + 1
            val chunkToLoad = if (
                _uiState.value.readingMode == ReadingMode.VERTICAL &&
                current > loadedEnd &&
                nextSequentialChunk <= targetChunk
            ) {
                nextSequentialChunk
            } else {
                targetChunk
            }
            ensureChunk(chunkToLoad)
            return
        }

        if (loadedEnd > 0 && current >= loadedEnd - PREFETCH_AHEAD_PAGES) {
            val nextChunk = (loadedChunks.maxOrNull() ?: -1) + 1
            ensureChunk(nextChunk)
        }
    }

    private fun ensureChunk(chunkIndex: Int) {
        val withinKnownTotal = _uiState.value.totalPages > 0 &&
            chunkIndex * EHentaiSource.PAGE_CHUNK_SIZE < _uiState.value.totalPages
        // Sem total conhecido, o prefetch segue hasMore. Com total, um bloco
        // dentro dele pode ser carregado mesmo depois do último bloco sequencial.
        if (chunkIndex < 0 || chunkIndex in loadedChunks) return
        if (!withinKnownTotal && !(_uiState.value.totalPages <= 0 && hasMore)) return
        if (_uiState.value.totalPages > 0 &&
            chunkIndex * EHentaiSource.PAGE_CHUNK_SIZE >= _uiState.value.totalPages
        ) {
            hasMore = false
            _uiState.value = _uiState.value.copy(endReached = true)
            return
        }
        if (_uiState.value.isLoadingMore) {
            pendingChunkIndex = chunkIndex
            return
        }
        loadChunk(chunkIndex)
    }

    private fun loadChunk(chunkIndex: Int) {
        val withinKnownTotal = _uiState.value.totalPages > 0 &&
            chunkIndex * EHentaiSource.PAGE_CHUNK_SIZE < _uiState.value.totalPages
        if (chunkIndex < 0 || chunkIndex in loadedChunks || (!hasMore && !withinKnownTotal)) return
        if (chunkJob?.isActive == true) {
            pendingChunkIndex = chunkIndex
            return
        }
        chunkJob = viewModelScope.launch {
            diagnostics.record(DiagnosticOperation.READER_CHUNK, DiagnosticOutcome.START, DiagnosticDetail.IMAGE_BATCH)
            val hasExistingPages = loadedPages.isNotEmpty()
            _uiState.value = _uiState.value.copy(
                state = if (hasExistingPages) UiState.Success(sortedPages()) else UiState.Loading,
                isLoadingMore = hasExistingPages || chunkIndex > 0
            )
            rateLimit.cancel()
            try {
                val result = source.pages(gid, token, chunkIndex, currentSite)
                result.pages.forEach { loadedPages[it.pageNumber] = it }
                loadedChunks += chunkIndex
                hasMore = result.hasMore
                failedChunkIndex = null

                val pages = sortedPages()
                _uiState.value = _uiState.value.copy(
                    pages = pages,
                    state = if (pages.isEmpty()) UiState.Empty else UiState.Success(pages),
                    totalPages = maxOf(_uiState.value.totalPages, result.totalPages),
                    isLoadingMore = false,
                    endReached = !result.hasMore
                )
                diagnostics.record(DiagnosticOperation.READER_CHUNK, if (pages.isEmpty()) DiagnosticOutcome.EMPTY else DiagnosticOutcome.SUCCESS, DiagnosticDetail.IMAGE_BATCH)
                requestPagesAroundCurrent(_uiState.value.currentPage)
            } catch (e: SourceException) {
                diagnostics.record(DiagnosticOperation.READER_CHUNK, e.error.toDiagnosticOutcome())
                failedChunkIndex = chunkIndex
                _uiState.value = _uiState.value.copy(
                    state = UiState.Error(
                        error = e.error,
                        autoRetryCountdownSeconds = if (e.error is SourceError.RateLimited) {
                            e.error.retryAfterSeconds
                        } else null
                    ),
                    isLoadingMore = false
                )
                rateLimit.handle(e.error)
            } catch (e: IOException) {
                diagnostics.record(DiagnosticOperation.READER_CHUNK, DiagnosticOutcome.OFFLINE)
                failedChunkIndex = chunkIndex
                _uiState.value = _uiState.value.copy(
                    state = UiState.Error(SourceError.Offline),
                    isLoadingMore = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                diagnostics.record(DiagnosticOperation.READER_CHUNK, DiagnosticOutcome.ERROR)
                failedChunkIndex = chunkIndex
                _uiState.value = _uiState.value.copy(
                    state = UiState.Error(SourceError.Unknown(e.message.orEmpty())),
                    isLoadingMore = false
                )
            } finally {
                chunkJob = null
                val pending = pendingChunkIndex
                pendingChunkIndex = null
                val pendingWithinKnownTotal = pending != null && _uiState.value.totalPages > 0 &&
                    pending * EHentaiSource.PAGE_CHUNK_SIZE < _uiState.value.totalPages
                if (pending != null && pending !in loadedChunks && (hasMore || pendingWithinKnownTotal)) {
                    loadChunk(pending)
                }
            }
        }
    }

    private fun publishPages() {
        val pages = sortedPages()
        val currentState = _uiState.value.state
        val nextState = when {
            currentState is UiState.Error -> currentState
            pages.isEmpty() -> UiState.Empty
            else -> UiState.Success(pages)
        }
        _uiState.value = _uiState.value.copy(pages = pages, state = nextState)
    }

    private fun sortedPages(): List<GalleryPage> = loadedPages.values.sortedBy { it.pageNumber }


    private fun setCountdown(seconds: Int?) {
        val current = _uiState.value.state
        if (current is UiState.Error) {
            _uiState.value = _uiState.value.copy(
                state = UiState.Error(current.error, seconds)
            )
        }
    }

    fun saveCurrentPage(onDone: (Boolean) -> Unit) {
        val page = _uiState.value.pages.firstOrNull { it.pageNumber == _uiState.value.currentPage }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { PageImageSaver.save(context, imageClient, page) }.getOrDefault(false)
            }
            diagnostics.event("reader", if (ok) "page saved" else "page save failed")
            onDone(ok)
        }
    }

    fun flushProgress() {
        val galleryId = gid
        val page = _uiState.value.currentPage
        if (galleryId <= 0L) return
        progressScope.launch {
            withContext(NonCancellable) {
                runCatching { library.updateProgressOnly(galleryId, page) }
            }
        }
    }

    override fun onCleared() {
        rateLimit.cancel()
        flushProgress()
        resolveJobs.values.forEach { it.cancel() }
        super.onCleared()
    }

    companion object {
        private const val PREFETCH_AHEAD_PAGES = 3
        private const val RESOLVE_AHEAD_PAGES = 2
    }
}
