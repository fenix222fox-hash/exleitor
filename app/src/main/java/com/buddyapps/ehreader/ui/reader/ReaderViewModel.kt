package com.buddyapps.ehreader.ui.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.data.source.EHentaiSource
import com.buddyapps.ehreader.data.repository.LibraryRepository
import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.domain.model.GalleryPage
import com.buddyapps.ehreader.domain.model.ReadingMode
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceException
import com.buddyapps.ehreader.domain.model.UiState
import com.buddyapps.ehreader.domain.source.HentaiSource
import com.buddyapps.ehreader.ui.common.RateLimitController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

data class ReaderUiState(
    val pages: List<GalleryPage> = emptyList(),
    val state: UiState<List<GalleryPage>> = UiState.Loading,
    val currentPage: Int = 1,
    val totalPages: Int = 0,
    val readingMode: ReadingMode = ReadingMode.HORIZONTAL,
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false
)

@HiltViewModel
class ReaderViewModel @Inject constructor(
    private val source: HentaiSource,
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val gid: Long = checkNotNull(savedStateHandle.get<Long>("gid"))
    private val token: String = checkNotNull(savedStateHandle.get<String>("token"))
    private val startPage: Int = savedStateHandle.get<Int>("startPage") ?: 1
    private val knownPageCount: Int = savedStateHandle.get<Int>("pageCount") ?: 0

    private val _uiState = MutableStateFlow(
        ReaderUiState(
            currentPage = startPage.coerceAtLeast(1),
            totalPages = knownPageCount,
            readingMode = settings.settings.value.readingMode
        )
    )
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private val loadedPages = linkedMapOf<Int, GalleryPage>()
    private val loadedChunks = mutableSetOf<Int>()
    private val resolvingPages = mutableSetOf<Int>()
    private var hasMore = true
    private var chunkJob: Job? = null

    private val rateLimit = RateLimitController(
        scope = viewModelScope,
        onCountdown = ::setCountdown,
        onRetry = { retry() }
    )

    init {
        viewModelScope.launch {
            val offline = runCatching { library.getOfflinePages(gid) }.getOrDefault(emptyList())
            offline.forEach { loadedPages[it.pageNumber] = it }
            if (offline.isNotEmpty()) {
                loadedChunks += (0 until ((offline.size + 19) / 20)).toSet()
            }
            val savedPage = runCatching { library.getLastReadPage(gid) }.getOrDefault(startPage)
            _uiState.value = _uiState.value.copy(
                currentPage = if (startPage > 1) startPage else savedPage.coerceAtLeast(1),
                totalPages = maxOf(knownPageCount, offline.size),
                readingMode = settings.settings.value.readingMode,
                pages = sortedPages(),
                state = if (offline.isNotEmpty() && offline.size >= knownPageCount && knownPageCount > 0) {
                    UiState.Success(sortedPages())
                } else {
                    UiState.Loading
                }
            )
            if (_uiState.value.state !is UiState.Success) loadChunk(0)
        }
    }

    fun retry() {
        chunkJob?.cancel()
        loadedPages.clear()
        loadedChunks.clear()
        resolvingPages.clear()
        hasMore = true
        rateLimit.cancel()
        loadChunk(0)
    }

    fun onPageChanged(page: Int) {
        val safePage = page.coerceAtLeast(1)
        _uiState.value = _uiState.value.copy(currentPage = safePage)

        viewModelScope.launch {
            runCatching { library.updateProgressOnly(gid, safePage) }
        }

        ensureChunk((safePage - 1) / EHentaiSource.PAGE_CHUNK_SIZE)
        ((safePage - 1)..(safePage + 2)).forEach { index ->
            sortedPages().getOrNull(index)?.let(::resolveIfNeeded)
        }
    }

    fun resolveIfNeeded(page: GalleryPage) {
        if (!page.resolvedImageUrl.isNullOrBlank() || !page.localFilePath.isNullOrBlank()) return
        if (page.pageNumber in resolvingPages) return
        resolvingPages += page.pageNumber
        viewModelScope.launch {
            try {
                val resolved = source.resolvePageImage(page)
                loadedPages[page.pageNumber] = resolved
                publishPages()
            } catch (_: Exception) {
                // Mantém a miniatura como fallback; o usuário pode tocar para recarregar.
            } finally {
                resolvingPages -= page.pageNumber
            }
        }
    }

    fun setReadingMode(mode: ReadingMode) {
        settings.updateReadingMode(mode)
        _uiState.value = _uiState.value.copy(readingMode = mode)
    }

    private fun publishPages() {
        val pages = sortedPages()
        _uiState.value = _uiState.value.copy(pages = pages, state = UiState.Success(pages))
    }

    private fun sortedPages(): List<GalleryPage> = loadedPages.values.sortedBy { it.pageNumber }

    private fun ensureChunk(chunkIndex: Int) {
        if (chunkIndex < 0 || chunkIndex in loadedChunks || !hasMore) return
        if (_uiState.value.isLoadingMore) return
        loadChunk(chunkIndex)
    }

    private fun loadChunk(chunkIndex: Int) {
        if (chunkJob?.isActive == true) return
        chunkJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingMore = chunkIndex > 0)
            rateLimit.cancel()
            try {
                val result = source.pages(gid, token, chunkIndex)
                result.pages.forEach { loadedPages[it.pageNumber] = it }
                loadedChunks += chunkIndex
                hasMore = result.hasMore
                publishPages()
                _uiState.value = _uiState.value.copy(
                    totalPages = maxOf(_uiState.value.totalPages, result.totalPages),
                    endReached = !result.hasMore
                )
            } catch (e: SourceException) {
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
                _uiState.value = _uiState.value.copy(
                    state = UiState.Error(SourceError.Offline),
                    isLoadingMore = false
                )
            }
        }
    }

    private fun setCountdown(seconds: Int?) {
        val current = _uiState.value.state
        if (current is UiState.Error) {
            _uiState.value = _uiState.value.copy(
                state = UiState.Error(current.error, seconds)
            )
        }
    }

    override fun onCleared() {
        rateLimit.cancel()
        super.onCleared()
    }
}
