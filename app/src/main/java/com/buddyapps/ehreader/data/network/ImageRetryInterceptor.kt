package com.buddyapps.ehreader.data.network

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/** Retries transient CDN failures for Coil without delaying HTML requests. */
class ImageRetryInterceptor(
    private val maxRetries: Int = 2,
    private val wait: (Long) -> Unit = Thread::sleep,
    private val onRetry: (Int) -> Unit = {},
    private val onFailure: (Int) -> Unit = {}
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        var attempt = 0
        var lastFailure: IOException? = null
        while (attempt <= maxRetries) {
            try {
                val response = chain.proceed(request)
                if (!response.code.isTransientImageFailure()) {
                    if (!response.isSuccessful) onFailure(response.code)
                    return response
                }
                if (attempt == maxRetries) { onFailure(response.code); return response }
                onRetry(response.code)
                response.close()
            } catch (error: IOException) {
                if (attempt == maxRetries) { onFailure(0); throw error }
                lastFailure = error
                onRetry(0)
            }
            wait(backoffMs(attempt))
            attempt++
        }
        throw lastFailure ?: IOException("Image request failed")
    }

    private fun backoffMs(attempt: Int): Long = 500L shl attempt

    private fun Int.isTransientImageFailure(): Boolean = this == 408 || this == 429 || this in 500..599
}
