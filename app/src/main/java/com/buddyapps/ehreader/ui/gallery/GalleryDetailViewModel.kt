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
import com.buddyapps.ehreader.domain.model.UiState
import com.buddyapps.ehreader.domain.source.HentaiSource
import com.buddyapps.ehreader.ui.common.RateLimitController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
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
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val gid: Long = checkNotNull(savedStateHandle.get<Long>("gid"))
    private val token: String = checkNotNull(savedStateHandle.get<String>("token"))

    private val _state = MutableStateFlow<UiState<GalleryDetail>>(UiState.Loading)
    val state: StateFlow<UiState<GalleryDetail>> = _state.asStateFlow()

    private val _previewPages = MutableStateFlow<List<GalleryPage>>(emptyList())
    val previewPages: StateFlow<List<GalleryPage>> = _previewPages.asStateFlow()
    val download: StateFlow<DownloadedGallery?> = library.observeDownload(gid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val _downloadBytes = MutableStateFlow(0L)
    val downloadBytes: StateFlow<Long> = _downloadBytes.asStateFlow()

    fun refreshDownloadBytes() {
        viewModelScope.launch {
            try {
                _downloadBytes.value = library.downloadedBytesForGallery(gid)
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

    val isFavorite: StateFlow<Boolean> = library.observeIsFavorite(gid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private var loadJob: Job? = null

    private val rateLimit = RateLimitController(
        scope = viewModelScope,
        onCountdown = ::setCountdown,
        onRetry = { load() }
    )

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                if (!settings.showGalleryPagePreviews) {
                    _previewPages.value = emptyList()
                } else if (_previewPages.value.isEmpty() && _state.value is UiState.Success) {
                    loadPreviewPages()
                }
            }
        }
        load()
    }

    private suspend fun loadPreviewPages() {
        if (!settingsRepository.settings.value.showGalleryPagePreviews) return
        val pages = try {
            source.pages(gid, token, 0).pages
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            emptyList()
        }
        if (settingsRepository.settings.value.showGalleryPagePreviews) _previewPages.value = pages
    }

    fun load() {
        loadJob?.cancel()
        rateLimit.cancel()
        loadJob = viewModelScope.launch {
            diagnostics.record(DiagnosticOperation.GALLERY_DETAIL, DiagnosticOutcome.START)
            _state.value = UiState.Loading
            try {
                val detail = source.gallery(gid, token)
                val savedPage = library.getLastReadPage(gid)
                library.saveProgress(detail, savedPage)
                _state.value = UiState.Success(detail)
                diagnostics.record(DiagnosticOperation.GALLERY_DETAIL, DiagnosticOutcome.SUCCESS, DiagnosticDetail.THUMBNAIL_BATCH)
                if (settingsRepository.settings.value.showGalleryPagePreviews) loadPreviewPages()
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
