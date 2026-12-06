package com.buddyapps.ehreader.ui.common

import com.buddyapps.ehreader.domain.model.SourceError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Detecta "excesso de requisições" e agenda nova tentativa automática,
 * expondo a contagem regressiva para a tela de erro.
 */
class RateLimitController(
    private val scope: CoroutineScope,
    private val onCountdown: (Int?) -> Unit,
    private val onRetry: () -> Unit
) {
    private var job: Job? = null

    fun handle(error: SourceError, retry: (() -> Unit)? = null) {
        if (error !is SourceError.RateLimited) return
        job?.cancel()
        job = scope.launch {
            var remaining = error.retryAfterSeconds.coerceAtLeast(1)
            while (remaining > 0) {
                onCountdown(remaining)
                delay(1_000L)
                remaining--
            }
            onCountdown(null)
            (retry ?: onRetry).invoke()
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        onCountdown(null)
    }
}
