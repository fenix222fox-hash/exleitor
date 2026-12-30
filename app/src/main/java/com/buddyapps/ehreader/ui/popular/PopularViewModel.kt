package com.buddyapps.ehreader.ui.popular

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.data.diagnostics.DiagnosticLogger
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOperation
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOutcome
import com.buddyapps.ehreader.data.diagnostics.DiagnosticDetail
import com.buddyapps.ehreader.data.diagnostics.toDiagnosticOutcome
import com.buddyapps.ehreader.domain.model.GallerySummary
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceException
import com.buddyapps.ehreader.domain.model.UiState
import com.buddyapps.ehreader.domain.source.HentaiSource
import com.buddyapps.ehreader.ui.common.RateLimitController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

@HiltViewModel
class PopularViewModel @Inject constructor(
    private val source: HentaiSource,
    private val settings: SettingsRepository,
    private val diagnostics: DiagnosticLogger,
    private val library: com.buddyapps.ehreader.data.repository.LibraryRepository,
    private val popularCache: com.buddyapps.ehreader.data.popular.PopularListCache
) : ViewModel() {
    val favoriteIds: kotlinx.coroutines.flow.StateFlow<Set<Long>> = library.observeFavoriteIds()
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), emptySet())

    fun toggleFavorite(summary: GallerySummary) {
        viewModelScope.launch {
            try {
                library.toggleFavorite(summary)
                diagnostics.record(DiagnosticOperation.FAVORITE, DiagnosticOutcome.SUCCESS)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                diagnostics.record(DiagnosticOperation.FAVORITE, DiagnosticOutcome.ERROR)
            }
        }
    }

    private val _state = MutableStateFlow<UiState<List<GallerySummary>>>(UiState.Loading)
    val state: StateFlow<UiState<List<GallerySummary>>> = _state.asStateFlow()
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()
    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()
    private val _endReached = MutableStateFlow(false)
    val endReached: StateFlow<Boolean> = _endReached.asStateFlow()
    private val _loadMoreError = MutableStateFlow<SourceError?>(null)
    val loadMoreError: StateFlow<SourceError?> = _loadMoreError.asStateFlow()
    fun consumeLoadMoreError() { _loadMoreError.value = null }
    private var cursor: String? = null
    private var loadJob: Job? = null
    private var loadGeneration: Long = 0L
    private val rateLimit = RateLimitController(scope = viewModelScope, onCountdown = ::setCountdown, onRetry = { load(true) })

    private var loadedCatalog: Pair<com.buddyapps.ehreader.domain.model.SourceSite, com.buddyapps.ehreader.domain.model.GalleryListLayout>? = null

    init {
        val cached = popularCache.read(settings.settings.value.sourceSite)
        if (cached.isNotEmpty()) _state.value = UiState.Success(cached)
        load(true)
    }

    fun onVisible() {
        val catalog = settings.settings.value.sourceSite to settings.settings.value.galleryListLayout
        if (loadedCatalog != null && loadedCatalog != catalog) load(true)
    }
    fun retry() = load(true)
    fun loadMore() {
        if (_isLoadingMore.value || _endReached.value || _state.value !is UiState.Success) return
        load(false)
    }

    private fun setCountdown(seconds: Int?) {
        val current = _state.value
        if (current is UiState.Error) _state.value = UiState.Error(current.error, seconds)
    }

    private fun load(refresh: Boolean) {
        loadedCatalog = settings.settings.value.sourceSite to settings.settings.value.galleryListLayout
        loadJob?.cancel()
        rateLimit.cancel()
        val generation = ++loadGeneration
        loadJob = viewModelScope.launch {
            diagnostics.record(DiagnosticOperation.POPULAR, DiagnosticOutcome.START, DiagnosticDetail.THUMBNAIL_BATCH)
            _isRefreshing.value = refresh && _state.value is UiState.Success
            if (refresh) {
                cursor = null
                _endReached.value = false
                if (_state.value !is UiState.Success) _state.value = UiState.Loading
            } else _isLoadingMore.value = true
            try {
                val result = source.popular(cursor)
                if (generation != loadGeneration) return@launch
                cursor = result.nextCursor
                _endReached.value = !result.hasMore || result.nextCursor.isNullOrBlank()
                val old = if (refresh) emptyList() else (_state.value as? UiState.Success<List<GallerySummary>>)?.data.orEmpty()
                val items = (old + result.items).distinctBy { it.gid }
                _state.value = if (items.isEmpty()) UiState.Empty else UiState.Success(items)
                if (refresh && items.isNotEmpty()) popularCache.write(settings.settings.value.sourceSite, items)
                diagnostics.record(DiagnosticOperation.POPULAR, if (items.isEmpty()) DiagnosticOutcome.EMPTY else DiagnosticOutcome.SUCCESS, DiagnosticDetail.THUMBNAIL_BATCH, sourceSite = settings.settings.value.sourceSite, layout = settings.settings.value.galleryListLayout, coverCount = result.items.count { it.coverUrl.isNotBlank() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: SourceException) {
                if (generation != loadGeneration) return@launch
                diagnostics.record(DiagnosticOperation.POPULAR, e.error.toDiagnosticOutcome())
                if (_state.value is UiState.Success) {
                    _loadMoreError.value = e.error
                    if (e.error is SourceError.RateLimited) rateLimit.handle(e.error)
                } else {
                    _state.value = UiState.Error(e.error, (e.error as? SourceError.RateLimited)?.retryAfterSeconds)
                    rateLimit.handle(e.error)
                }
            } catch (e: IOException) {
                if (generation != loadGeneration) return@launch
                diagnostics.record(DiagnosticOperation.POPULAR, DiagnosticOutcome.OFFLINE)
                if (_state.value is UiState.Success) {
                    _loadMoreError.value = SourceError.Offline
                } else {
                    _state.value = UiState.Error(SourceError.Offline)
                }
            } catch (e: Exception) {
                if (generation != loadGeneration) return@launch
                diagnostics.record(DiagnosticOperation.POPULAR, DiagnosticOutcome.ERROR)
                if (_state.value is UiState.Success) {
                    _loadMoreError.value = SourceError.Unknown(e.message.orEmpty())
                } else {
                    _state.value = UiState.Error(SourceError.Unknown(e.message.orEmpty()))
                }
            } finally {
                if (generation == loadGeneration) {
                    _isRefreshing.value = false
                    _isLoadingMore.value = false
                }
            }
        }
    }

    override fun onCleared() { rateLimit.cancel(); super.onCleared() }
}
