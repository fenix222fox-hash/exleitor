package com.buddyapps.ehreader.domain.model

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data object Empty : UiState<Nothing>
    data class Error(
        val error: SourceError,
        val autoRetryCountdownSeconds: Int? = null
    ) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
}
