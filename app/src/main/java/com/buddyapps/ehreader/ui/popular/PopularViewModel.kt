package com.buddyapps.ehreader.ui.popular

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.domain.model.GallerySummary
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
class PopularViewModel @Inject constructor(
    private val source: HentaiSource
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<List<GallerySummary>>>(UiState.Loading)
    val state: StateFlow<UiState<List<GallerySummary>>> = _state.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private var loadJob: Job? = null

    private val rateLimit = RateLimitController(
        scope = viewModelScope,
        onCountdown = ::setCountdown,
        onRetry = { load() }
    )

    init {
        load()
    }

    fun retry() = load()

    private fun setCountdown(seconds: Int?) {
        val current = _state.value
        if (current is UiState.Error) {
            _state.value = UiState.Error(current.error, seconds)
        }
    }

    private fun load() {
        loadJob?.cancel()
        rateLimit.cancel()
        loadJob = viewModelScope.launch {
            _isRefreshing.value = _state.value is UiState.Success
            if (_state.value !is UiState.Success) _state.value = UiState.Loading
            try {
                val result = source.popular()
                _state.value = if (result.items.isEmpty()) {
                    UiState.Empty
                } else {
                    UiState.Success(result.items.distinctBy { it.gid })
                }
            } catch (e: SourceException) {
                _state.value = UiState.Error(
                    error = e.error,
                    autoRetryCountdownSeconds = if (e.error is SourceError.RateLimited) {
                        e.error.retryAfterSeconds
                    } else null
                )
                rateLimit.handle(e.error)
            } catch (e: IOException) {
                _state.value = UiState.Error(SourceError.Offline)
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    override fun onCleared() {
        rateLimit.cancel()
        super.onCleared()
    }
}
