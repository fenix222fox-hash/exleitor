package com.buddyapps.ehreader.ui.gallery

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.data.download.DownloadManagerRepository
import com.buddyapps.ehreader.data.repository.LibraryRepository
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

@HiltViewModel
class GalleryDetailViewModel @Inject constructor(
    private val source: HentaiSource,
    private val library: LibraryRepository,
    private val downloadManager: DownloadManagerRepository,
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
        viewModelScope.launch { _downloadBytes.value = library.downloadedBytesForGallery(gid) }
    }

    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    val isFavorite: StateFlow<Boolean> = library.observeIsFavorite(gid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private var loadJob: Job? = null

    private val rateLimit = RateLimitController(
        scope = viewModelScope,
        onCountdown = ::setCountdown,
        onRetry = { load() }
    )

    init {
        load()
    }

    fun load() {
        loadJob?.cancel()
        rateLimit.cancel()
        loadJob = viewModelScope.launch {
            _state.value = UiState.Loading
            try {
                val detail = source.gallery(gid, token)
                val savedPage = library.getLastReadPage(gid)
                library.saveProgress(detail, savedPage)
                _state.value = UiState.Success(detail)
                val preview = try { source.pages(gid, token, 0).pages } catch (cancel: CancellationException) { throw cancel } catch (_: Exception) { emptyList() }
                _previewPages.value = preview
            } catch (e: SourceException) {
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
                _state.value = UiState.Error(SourceError.Offline)
            } catch (e: Exception) {
                _state.value = UiState.Error(SourceError.Unknown(e.message.orEmpty()))
            }
        }
    }

    fun toggleFavorite() {
        val detail = (_state.value as? UiState.Success<GalleryDetail>)?.data ?: return
        viewModelScope.launch {
            val added = library.toggleFavorite(detail)
            _messages.tryEmit(if (added) R.string.msg_favorite_added else R.string.msg_favorite_removed)
        }
    }

    fun download() {
        val detail = (_state.value as? UiState.Success<GalleryDetail>)?.data ?: return
        viewModelScope.launch {
            downloadManager.enqueueOrResume(detail)
            _messages.tryEmit(R.string.msg_download_queued)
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
