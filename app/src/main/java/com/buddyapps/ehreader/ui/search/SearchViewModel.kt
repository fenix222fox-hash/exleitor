package com.buddyapps.ehreader.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.EhCategory
import com.buddyapps.ehreader.domain.model.GallerySummary
import com.buddyapps.ehreader.domain.model.SearchFilter
import com.buddyapps.ehreader.domain.model.PublishedDateFilter
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceException
import com.buddyapps.ehreader.domain.model.UiState
import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.data.repository.LibraryRepository
import com.buddyapps.ehreader.data.diagnostics.DiagnosticLogger
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOperation
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOutcome
import com.buddyapps.ehreader.data.diagnostics.DiagnosticDetail
import com.buddyapps.ehreader.data.diagnostics.toDiagnosticOutcome
import com.buddyapps.ehreader.domain.source.HentaiSource
import com.buddyapps.ehreader.ui.common.RateLimitController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val source: HentaiSource,
    private val settings: SettingsRepository,
    private val library: LibraryRepository,
    private val diagnostics: DiagnosticLogger,
    private val tagSuggest: com.buddyapps.ehreader.data.network.TagSuggestClient,
    private val authRepository: com.buddyapps.ehreader.data.network.AuthRepository,
    private val catalogSwitcher: com.buddyapps.ehreader.data.settings.CatalogSwitcher
) : ViewModel() {
    val sourceSite = settings.settings.map { it.sourceSite }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), settings.settings.value.sourceSite)
    val loggedIn = authRepository.loginStatus.map { it.isLoggedIn }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), authRepository.loginStatus.value.isLoggedIn)

    fun switchCatalog(site: com.buddyapps.ehreader.domain.model.SourceSite) {
        if (!catalogSwitcher.select(site, authRepository.loginStatus.value.isLoggedIn)) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { catalogSwitcher.clearDiskCache() }
    }

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _categories = MutableStateFlow<Set<EhCategory>>(emptySet())
    val categories: StateFlow<Set<EhCategory>> = _categories.asStateFlow()

    private val _translatedOnly = MutableStateFlow(false)
    val translatedOnly: StateFlow<Boolean> = _translatedOnly.asStateFlow()

    private val _language = MutableStateFlow<String?>(null)
    val language: StateFlow<String?> = _language.asStateFlow()

    private val _minPages = MutableStateFlow("")
    val minPages: StateFlow<String> = _minPages.asStateFlow()
    private val _maxPages = MutableStateFlow("")
    val maxPages: StateFlow<String> = _maxPages.asStateFlow()
    private val _excludedTags = MutableStateFlow("")
    val excludedTags: StateFlow<String> = _excludedTags.asStateFlow()
    private val _publishedFrom = MutableStateFlow("")
    val publishedFrom: StateFlow<String> = _publishedFrom.asStateFlow()
    private val _publishedTo = MutableStateFlow("")
    val publishedTo: StateFlow<String> = _publishedTo.asStateFlow()
    val savedSearches = settings.savedSearches
    val recentSearches = settings.recentSearches
    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()
    private var suggestJob: Job? = null

    val favoriteIds: StateFlow<Set<Long>> = library.observeFavoriteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    private val _state = MutableStateFlow<UiState<List<GallerySummary>>>(UiState.Loading)
    val state: StateFlow<UiState<List<GallerySummary>>> = _state.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _endReached = MutableStateFlow(false)
    val endReached: StateFlow<Boolean> = _endReached.asStateFlow()

    private val _loadMoreError = MutableStateFlow<SourceError?>(null)
    val loadMoreError: StateFlow<SourceError?> = _loadMoreError.asStateFlow()

    private var cursor: String? = null

    // Filtro aplicado na última carga com paginação (cursor não nulo). Ao
    // carregar mais (refresh=false) usa este snapshot para não misturar um
    // filtro editado com o cursor de uma consulta anterior.
    private var appliedFilter: SearchFilter? = null

    private companion object { const val MAX_DATE_FILTER_PAGES = 10 }
    private var loadJob: Job? = null
    private var loadGeneration: Long = 0L

    private val rateLimit = RateLimitController(
        scope = viewModelScope,
        onCountdown = ::setCountdown,
        onRetry = { load(refresh = true) }
    )

    private var started = false
    private var loadedCatalog: Pair<com.buddyapps.ehreader.domain.model.SourceSite, com.buddyapps.ehreader.domain.model.GalleryListLayout>? = null

    fun onVisible() {
        val catalog = settings.settings.value.sourceSite to settings.settings.value.galleryListLayout
        if (started && loadedCatalog != null && loadedCatalog != catalog) load(refresh = true)
    }

    fun start(initialQuery: String = "") {
        if (started) return
        started = true
        if (initialQuery.isNotBlank()) _query.value = initialQuery
        load(refresh = true)
    }

    fun onQueryChange(value: String) {
        _query.value = value
        suggestJob?.cancel()
        suggestJob = viewModelScope.launch {
            kotlinx.coroutines.delay(280)
            val token = value.substringAfterLast(' ').trim()
            if (token.length < 2) {
                _suggestions.value = emptyList()
                return@launch
            }
            val remote = tagSuggest.suggest(token)
            val local = settings.tagHistory().filter { it.contains(token, ignoreCase = true) }
            _suggestions.value = (remote + local).distinct().take(8)
        }
    }

    fun applySuggestion(tag: String) {
        val prefix = _query.value.substringBeforeLast(' ', missingDelimiterValue = "")
        _query.value = if (prefix.isBlank()) tag else "$prefix $tag"
        settings.rememberTag(tag)
        _suggestions.value = emptyList()
    }

    fun removeRecentSearch(value: String) = settings.removeRecentSearch(value)
    fun clearRecentSearches() = settings.clearRecentSearches()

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

    fun clearAllFilters() {
        _query.value = ""
        _categories.value = emptySet()
        _translatedOnly.value = false
        _language.value = null
        _minPages.value = ""
        _maxPages.value = ""
        _excludedTags.value = ""
        _publishedFrom.value = ""
        _publishedTo.value = ""
        load(refresh = true)
    }

    fun setPublishedPeriod(from: String, to: String) {
        _publishedFrom.value = from.filter { it.isDigit() || it == '-' }.take(10)
        _publishedTo.value = to.filter { it.isDigit() || it == '-' }.take(10)
    }

    fun setAdvancedFilters(min: String, max: String, excluded: String) {
        _minPages.value = min.filter(Char::isDigit).take(5)
        _maxPages.value = max.filter(Char::isDigit).take(5)
        _excludedTags.value = excluded
    }

    fun applyAdvancedFilters() = load(refresh = true)
    fun saveCurrentSearch() {
        val filter = currentFilter()
        val payload = org.json.JSONObject()
            .put("query", filter.query)
            .put("translatedOnly", filter.translatedOnly)
            .put("language", filter.language ?: "")
            .put("minPages", filter.minPages ?: "")
            .put("maxPages", filter.maxPages ?: "")
            .put("excluded", filter.excludedTags.joinToString(","))
            .put("from", filter.publishedFrom ?: "")
            .put("to", filter.publishedTo ?: "")
            .put("categories", filter.categories.joinToString(",") { it.name })
            .toString()
        settings.saveSearch(payload)
    }

    fun savedSearchLabel(value: String): String =
        runCatching { org.json.JSONObject(value).optString("query") }.getOrNull()?.ifBlank { null } ?: value

    fun applySavedSearch(value: String) {
        val json = runCatching { org.json.JSONObject(value) }.getOrNull()
        if (json == null) {
            _query.value = value
        } else {
            _query.value = json.optString("query")
            _translatedOnly.value = json.optBoolean("translatedOnly")
            _language.value = json.optString("language").ifBlank { null }
            _minPages.value = json.optString("minPages")
            _maxPages.value = json.optString("maxPages")
            _excludedTags.value = json.optString("excluded")
            _publishedFrom.value = json.optString("from")
            _publishedTo.value = json.optString("to")
            _categories.value = json.optString("categories").split(',').mapNotNull { name ->
                runCatching { EhCategory.valueOf(name) }.getOrNull()
            }.toSet()
        }
        load(refresh = true)
    }
    fun removeSavedSearch(value: String) = settings.removeSavedSearch(value)

    fun submit() {
        settings.rememberSearch(_query.value)
        _query.value.split(' ').filter { it.contains(':') }.forEach(settings::rememberTag)
        load(refresh = true)
    }

    fun retry() = load(refresh = true)
    fun consumeLoadMoreError() { _loadMoreError.value = null }

    fun loadMore() {
        if (_isLoadingMore.value || _endReached.value || _state.value !is UiState.Success) return
        load(refresh = false)
    }

    private fun currentFilter(): SearchFilter = SearchFilter(
        query = _query.value,
        categories = _categories.value,
        translatedOnly = _translatedOnly.value,
        language = _language.value,
        minPages = _minPages.value.toIntOrNull(),
        maxPages = _maxPages.value.toIntOrNull(),
        excludedTags = _excludedTags.value.split(',').map(String::trim).filter(String::isNotBlank).toSet(),
        publishedFrom = _publishedFrom.value.takeIf { PublishedDateFilter.isValidBound(it) },
        publishedTo = _publishedTo.value.takeIf { PublishedDateFilter.isValidBound(it) }
    )

    private fun filterByPublishedPeriod(items: List<GallerySummary>, filter: SearchFilter): List<GallerySummary> {
        if (!filter.hasPublishedPeriod()) return items
        return items.filter { gallery ->
            PublishedDateFilter.matches(gallery.postedAt, filter.publishedFrom, filter.publishedTo)
        }
    }

    private fun SearchFilter.hasPublishedPeriod(): Boolean = publishedFrom != null || publishedTo != null

    private fun setCountdown(seconds: Int?) {
        val current = _state.value
        if (current is UiState.Error) {
            _state.value = UiState.Error(current.error, seconds)
        }
    }

    private fun load(refresh: Boolean, isRateLimitRetry: Boolean = false) {
        loadedCatalog = settings.settings.value.sourceSite to settings.settings.value.galleryListLayout
        loadJob?.cancel()
        if (!isRateLimitRetry) rateLimit.cancel()
        val generation = ++loadGeneration
        loadJob = viewModelScope.launch {
            diagnostics.record(DiagnosticOperation.SEARCH, DiagnosticOutcome.START, DiagnosticDetail.THUMBNAIL_BATCH)
            if (refresh) {
                cursor = null
                _endReached.value = false
                _loadMoreError.value = null
                _isRefreshing.value = _state.value is UiState.Success
                if (_state.value !is UiState.Success) _state.value = UiState.Loading
            } else {
                _isLoadingMore.value = true
                _loadMoreError.value = null
            }

            try {
                val filter = if (refresh) {
                    currentFilter().also { appliedFilter = it }
                } else {
                    appliedFilter ?: currentFilter()
                }
                var result = source.search(filter, cursor)
                var filtered = filterByPublishedPeriod(result.items, filter)
                var pagesScanned = 1
                while (filter.hasPublishedPeriod() && filtered.isEmpty() && result.hasMore && !result.nextCursor.isNullOrBlank() && pagesScanned < MAX_DATE_FILTER_PAGES) {
                    cursor = result.nextCursor
                    result = source.search(filter, cursor)
                    filtered = filterByPublishedPeriod(result.items, filter)
                    pagesScanned++
                }
                if (generation != loadGeneration) return@launch
                cursor = result.nextCursor
                _endReached.value = !result.hasMore || result.nextCursor.isNullOrBlank()
                val existing = if (refresh) {
                    emptyList()
                } else {
                    (_state.value as? UiState.Success<List<GallerySummary>>)?.data.orEmpty()
                }
                val items = (existing + filtered).distinctBy { it.gid }
                _state.value = if (items.isEmpty() && !filter.hasPublishedPeriod()) UiState.Empty else UiState.Success(items)
                diagnostics.record(DiagnosticOperation.SEARCH, if (items.isEmpty()) DiagnosticOutcome.EMPTY else DiagnosticOutcome.SUCCESS, DiagnosticDetail.THUMBNAIL_BATCH, sourceSite = settings.settings.value.sourceSite, layout = settings.settings.value.galleryListLayout, coverCount = result.items.count { it.coverUrl.isNotBlank() })
            } catch (e: SourceException) {
                diagnostics.record(
                    DiagnosticOperation.SEARCH,
                    e.error.toDiagnosticOutcome(),
                    reason = "${e.error::class.simpleName}:${e.message}"
                )
                if (generation != loadGeneration) return@launch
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
                    if (e.error is SourceError.RateLimited) rateLimit.handle(e.error) { load(refresh = false, isRateLimitRetry = true) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                if (generation != loadGeneration) return@launch
                diagnostics.record(DiagnosticOperation.SEARCH, DiagnosticOutcome.OFFLINE, reason = "IOException:${e.javaClass.simpleName}")
                val error = SourceError.Offline
                if (generation != loadGeneration) return@launch
                if (refresh || _state.value !is UiState.Success<List<GallerySummary>>) {
                    _state.value = UiState.Error(error)
                } else {
                    _loadMoreError.value = error
                }
            } catch (e: Exception) {
                if (generation != loadGeneration) return@launch
                diagnostics.record(DiagnosticOperation.SEARCH, DiagnosticOutcome.ERROR, reason = "${e.javaClass.simpleName}:${e.message.orEmpty()}")
                val error = SourceError.Unknown(e.message.orEmpty())
                if (refresh || _state.value !is UiState.Success<List<GallerySummary>>) _state.value = UiState.Error(error)
                else _loadMoreError.value = error
            } finally {
                if (generation == loadGeneration) {
                    _isLoadingMore.value = false
                    _isRefreshing.value = false
                }
            }
        }
    }

    fun toggleFavorite(summary: GallerySummary) {
        viewModelScope.launch {
            try {
                val added = library.toggleFavorite(summary)
                diagnostics.record(DiagnosticOperation.FAVORITE, DiagnosticOutcome.SUCCESS)
                _messages.tryEmit(if (added) R.string.msg_favorite_added else R.string.msg_favorite_removed)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                diagnostics.record(DiagnosticOperation.FAVORITE, DiagnosticOutcome.ERROR)
                _messages.tryEmit(R.string.msg_action_failed)
            }
        }
    }

    override fun onCleared() {
        rateLimit.cancel()
        super.onCleared()
    }
}
