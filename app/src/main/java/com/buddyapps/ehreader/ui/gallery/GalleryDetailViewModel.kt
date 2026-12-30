package com.buddyapps.ehreader.ui.gallery

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.data.download.DownloadManagerRepository
import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.data.repository.LibraryRepository
import com.buddyapps.ehreader.data.diagnostics.DiagnosticLogger
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOperation
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOutcome
import com.buddyapps.ehreader.data.diagnostics.DiagnosticDetail
import com.buddyapps.ehreader.data.diagnostics.toDiagnosticOutcome
import com.buddyapps.ehreader.domain.model.GalleryDetail
import com.buddyapps.ehreader.domain.model.GalleryPage
import com.buddyapps.ehreader.domain.model.DownloadedGallery
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceException
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.model.UiState
import com.buddyapps.ehreader.domain.source.HentaiSource
import com.buddyapps.ehreader.ui.common.RateLimitController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

@HiltViewModel
class GalleryDetailViewModel @Inject constructor(
    private val source: HentaiSource,
    private val library: LibraryRepository,
    private val downloadManager: DownloadManagerRepository,
    private val diagnostics: DiagnosticLogger,
    private val settingsRepository: SettingsRepository,
    private val authRepository: com.buddyapps.ehreader.data.network.AuthRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private var currentGid: Long = -1L
    private var currentToken: String = ""
    private var currentSite: SourceSite = SourceSite.E_HENTAI
    private val galleryId = MutableStateFlow(-1L)

    fun setGallery(gid: Long, token: String, site: SourceSite) {
        currentGid = gid
        currentToken = token
        currentSite = com.buddyapps.ehreader.data.network.ImageRefererPolicy.siteForLoggedOutRoute(
            site,
            authRepository.loginStatus.value.isLoggedIn
        )
        galleryId.value = gid
    }

    private val _state = MutableStateFlow<UiState<GalleryDetail>>(UiState.Loading)
    val state: StateFlow<UiState<GalleryDetail>> = _state.asStateFlow()

    private val _previewPages = MutableStateFlow<List<GalleryPage>>(emptyList())
    val previewPages: StateFlow<List<GalleryPage>> = _previewPages.asStateFlow()
    private val _previewLoading = MutableStateFlow(false)
    val previewLoading: StateFlow<Boolean> = _previewLoading.asStateFlow()
    private val _previewError = MutableStateFlow(false)
    val previewError: StateFlow<Boolean> = _previewError.asStateFlow()
    private val _previewHasMore = MutableStateFlow(false)
    val previewHasMore: StateFlow<Boolean> = _previewHasMore.asStateFlow()
    private var previewChunk = 0
    private var previewJob: Job? = null
    @OptIn(ExperimentalCoroutinesApi::class)
    val showPagePreviews: StateFlow<Boolean> = settingsRepository.settings
        .flatMapLatest { flowOf(it.showGalleryPagePreviews) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), settingsRepository.settings.value.showGalleryPagePreviews)
    private val _lastReadPage = MutableStateFlow(1)
    val lastReadPage: StateFlow<Int> = _lastReadPage.asStateFlow()
    @OptIn(ExperimentalCoroutinesApi::class)
    val download: StateFlow<DownloadedGallery?> = galleryId
        .flatMapLatest { gid -> if (gid <= 0L) flowOf(null) else library.observeDownload(gid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val _downloadBytes = MutableStateFlow(0L)
    val downloadBytes: StateFlow<Long> = _downloadBytes.asStateFlow()

    fun refreshDownloadBytes() {
        viewModelScope.launch {
            try {
                _downloadBytes.value = library.downloadedBytesForGallery(currentGid)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Informational byte-count refresh: keep the previous value
                // instead of crashing. No snackbar — a failure here is not
                // an action the user asked for.
            }
        }
    }

    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    private val _searchTag = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val searchTag: SharedFlow<String> = _searchTag.asSharedFlow()

    fun searchByTag(tag: String) {
        _searchTag.tryEmit(tag)
    }

    fun continueReading(onPageReady: (Int) -> Unit) {
        viewModelScope.launch {
            val page = runCatching { library.getLastReadPage(currentGid) }.getOrDefault(1).coerceAtLeast(1)
            _lastReadPage.value = page
            onPageReady(page)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val isFavorite: StateFlow<Boolean> = galleryId
        .flatMapLatest { gid -> if (gid <= 0L) flowOf(false) else library.observeIsFavorite(gid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private var loadJob: Job? = null

    private val rateLimit = RateLimitController(
        scope = viewModelScope,
        onCountdown = ::setCountdown,
        onRetry = { load() }
    )

    init {
        // Não carrega automaticamente: a tela chama loadGallery() com os
        // parâmetros da rota (gid/token/sourceSite) após a composição.
        // Evita chamada de API com gid/token inválidos antes da navegação.
    }

    fun loadGallery(gid: Long, token: String, site: SourceSite) {
        setGallery(gid, token, site)
        load()
    }

    private val _previewSession = MutableStateFlow(false)
    val previewSession: StateFlow<Boolean> = _previewSession.asStateFlow()

    fun loadPreviewsForThisGallery() {
        _previewSession.value = true
        if (_previewPages.value.isEmpty() && !_previewLoading.value) {
            previewJob?.cancel()
            previewJob = viewModelScope.launch { loadPreviewChunk(0) }
        }
    }

    fun loadMorePreviews() {
        if (!settingsRepository.settings.value.showGalleryPagePreviews && !_previewSession.value) return
        if (_previewLoading.value || !_previewHasMore.value) return
        previewJob?.cancel()
        previewJob = viewModelScope.launch { loadPreviewChunk(previewChunk + 1) }
    }

    fun retryPreviews() {
        if (!settingsRepository.settings.value.showGalleryPagePreviews && !_previewSession.value) return
        previewJob?.cancel()
        previewJob = viewModelScope.launch { loadPreviewChunk(if (_previewPages.value.isEmpty()) 0 else previewChunk) }
    }

    private suspend fun loadPreviewChunk(chunkIndex: Int) {
        if (!settingsRepository.settings.value.showGalleryPagePreviews && !_previewSession.value) return
        _previewLoading.value = true
        _previewError.value = false
        try {
            val chunk = source.pages(currentGid, currentToken, chunkIndex, currentSite)
            val merged = (_previewPages.value + chunk.pages).distinctBy { it.pageNumber }.sortedBy { it.pageNumber }
            _previewPages.value = merged
            previewChunk = chunkIndex
            _previewHasMore.value = chunk.hasMore
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            _previewError.value = true
        } finally {
            _previewLoading.value = false
        }
    }

    fun load() {
        loadJob?.cancel()
        rateLimit.cancel()
        loadJob = viewModelScope.launch {
            diagnostics.record(DiagnosticOperation.GALLERY_DETAIL, DiagnosticOutcome.START)
            _state.value = UiState.Loading
            try {
                val detail = source.gallery(currentGid, currentToken, currentSite)
                val savedPage = library.getLastReadPage(currentGid).coerceAtLeast(1)
                _lastReadPage.value = savedPage
                library.saveProgress(detail, savedPage)
                _state.value = UiState.Success(detail)
                diagnostics.record(DiagnosticOperation.GALLERY_DETAIL, DiagnosticOutcome.SUCCESS, DiagnosticDetail.THUMBNAIL_BATCH)
                _previewPages.value = emptyList()
                previewChunk = 0
                _previewHasMore.value = false
                _previewError.value = false
                _previewSession.value = false
                if (settingsRepository.settings.value.showGalleryPagePreviews) loadPreviewChunk(0)
            } catch (e: SourceException) {
                diagnostics.record(DiagnosticOperation.GALLERY_DETAIL, e.error.toDiagnosticOutcome())
                _state.value = UiState.Error(
                    error = e.error,
                    autoRetryCountdownSeconds = if (e.error is SourceError.RateLimited) {
                        e.error.retryAfterSeconds
                    } else null
                )
                rateLimit.handle(e.error)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                diagnostics.record(DiagnosticOperation.GALLERY_DETAIL, DiagnosticOutcome.OFFLINE)
                _state.value = UiState.Error(SourceError.Offline)
            } catch (e: Exception) {
                diagnostics.record(DiagnosticOperation.GALLERY_DETAIL, DiagnosticOutcome.ERROR)
                _state.value = UiState.Error(SourceError.Unknown(e.message.orEmpty()))
            }
        }
    }

    fun toggleFavorite() {
        val detail = (_state.value as? UiState.Success<GalleryDetail>)?.data ?: return
        viewModelScope.launch {
            try {
                val added = library.toggleFavorite(detail)
                diagnostics.record(DiagnosticOperation.FAVORITE, DiagnosticOutcome.SUCCESS)
                _messages.tryEmit(if (added) R.string.msg_favorite_added else R.string.msg_favorite_removed)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Was uncaught in viewModelScope and crashed the app (H1).
                diagnostics.record(DiagnosticOperation.FAVORITE, DiagnosticOutcome.ERROR)
                _messages.tryEmit(R.string.msg_action_failed)
            }
        }
    }

    fun download() {
        val detail = (_state.value as? UiState.Success<GalleryDetail>)?.data ?: return
        viewModelScope.launch {
            try {
                downloadManager.enqueueOrResume(detail)
                diagnostics.record(DiagnosticOperation.DOWNLOAD, DiagnosticOutcome.SUCCESS)
                _messages.tryEmit(R.string.msg_download_queued)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Was uncaught in viewModelScope and crashed the app (H1).
                diagnostics.record(DiagnosticOperation.DOWNLOAD, DiagnosticOutcome.ERROR)
                _messages.tryEmit(R.string.msg_action_failed)
            }
        }
    }

    private fun setCountdown(seconds: Int?) {
        val current = _state.value
        if (current is UiState.Error) {
            _state.value = UiState.Error(current.error, seconds)
        }
    }

    override fun onCleared() {
        rateLimit.cancel()
        super.onCleared()
    }
}
