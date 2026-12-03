package com.buddyapps.ehreader.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.domain.model.EhCategory
import com.buddyapps.ehreader.domain.model.GallerySummary
import com.buddyapps.ehreader.domain.model.SearchFilter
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

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val source: HentaiSource
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _categories = MutableStateFlow<Set<EhCategory>>(emptySet())
    val categories: StateFlow<Set<EhCategory>> = _categories.asStateFlow()

    private val _translatedOnly = MutableStateFlow(false)
    val translatedOnly: StateFlow<Boolean> = _translatedOnly.asStateFlow()

    private val _language = MutableStateFlow<String?>(null)
    val language: StateFlow<String?> = _language.asStateFlow()

    private val _state = MutableStateFlow<UiState<List<GallerySummary>>>(UiState.Loading)
    val state: StateFlow<UiState<List<GallerySummary>>> = _state.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _endReached = MutableStateFlow(false)
    val endReached: StateFlow<Boolean> = _endReached.asStateFlow()

    private val _loadMoreError = MutableStateFlow<SourceError?>(null)
    val loadMoreError: StateFlow<SourceError?> = _loadMoreError.asStateFlow()

    private var cursor: String? = null
    private var loadJob: Job? = null

    private val rateLimit = RateLimitController(
        scope = viewModelScope,
        onCountdown = ::setCountdown,
        onRetry = { load(refresh = true) }
    )

    init {
        load(refresh = true)
    }

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun clearQuery() {
        _query.value = ""
        load(refresh = true)
    }

    fun toggleCategory(category: EhCategory) {
        val current = _categories.value
        _categories.value = if (category in current) current - category else current + category
        load(refresh = true)
    }

    fun setTranslatedOnly(value: Boolean) {
        _translatedOnly.value = value
        load(refresh = true)
    }

    fun setLanguage(value: String?) {
        _language.value = value
        load(refresh = true)
    }

    fun submit() = load(refresh = true)

    fun retry() = load(refresh = true)

    fun loadMore() {
        if (_isLoadingMore.value || _endReached.value || _state.value !is UiState.Success) return
        load(refresh = false)
    }

    private fun currentFilter(): SearchFilter = SearchFilter(
        query = _query.value,
        categories = _categories.value,
        translatedOnly = _translatedOnly.value,
        language = _language.value
    )

    private fun setCountdown(seconds: Int?) {
        val current = _state.value
        if (current is UiState.Error) {
            _state.value = UiState.Error(current.error, seconds)
        }
    }

    private fun load(refresh: Boolean) {
        loadJob?.cancel()
        rateLimit.cancel()
        loadJob = viewModelScope.launch {
            if (refresh) {
                cursor = null
                _endReached.value = false
                _loadMoreError.value = null
                _state.value = UiState.Loading
            } else {
                _isLoadingMore.value = true
                _loadMoreError.value = null
            }

            try {
                val result = source.search(currentFilter(), cursor)
                cursor = result.nextCursor
                _endReached.value = !result.hasMore || result.nextCursor.isNullOrBlank()
                val existing = if (refresh) {
                    emptyList()
                } else {
                    (_state.value as? UiState.Success<List<GallerySummary>>)?.data.orEmpty()
                }
                val items = (existing + result.items).distinctBy { it.gid }
                _state.value = if (items.isEmpty()) UiState.Empty else UiState.Success(items)
            } catch (e: SourceException) {
                if (refresh || _state.value !is UiState.Success<List<GallerySummary>>) {
                    _state.value = UiState.Error(
                        error = e.error,
                        autoRetryCountdownSeconds = if (e.error is SourceError.RateLimited) {
                            e.error.retryAfterSeconds
                        } else null
                    )
                    rateLimit.handle(e.error)
                } else {
                    _loadMoreError.value = e.error
                }
            } catch (e: IOException) {
                val error = SourceError.Offline
                if (refresh || _state.value !is UiState.Success<List<GallerySummary>>) {
                    _state.value = UiState.Error(error)
                } else {
                    _loadMoreError.value = error
                }
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    override fun onCleared() {
        rateLimit.cancel()
        super.onCleared()
    }
}
