package com.buddyapps.ehreader.data.network

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException

data class ImageRequestFailure(
    val host: String,
    val httpCode: Int? = null,
    val exceptionClass: String? = null,
    val message: String? = null,
    val canceled: Boolean = false
) {
    fun logLine(phase: String): String {
        val status = httpCode?.toString() ?: "none"
        val type = exceptionClass ?: "none"
        val detail = message?.take(120).orEmpty().ifBlank { "none" }
        return "$phase host=$host status=$status exception=$type message=$detail canceled=$canceled"
    }
}

/** Retries transient CDN failures for Coil without delaying HTML requests. */
class ImageRetryInterceptor(
    private val maxRetries: Int = 2,
    private val wait: (Long) -> Unit = Thread::sleep,
    private val onRetry: (ImageRequestFailure) -> Unit = {},
    private val onFailure: (ImageRequestFailure) -> Unit = {}
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host
        var attempt = 0
        var lastFailure: IOException? = null
        while (attempt <= maxRetries) {
            if (chain.call().isCanceled()) {
                throw IOException("Canceled")
            }
            try {
                val response = chain.proceed(request)
                if (!response.code.isTransientImageFailure()) {
                    if (!response.isSuccessful) {
                        onFailure(ImageRequestFailure(host = host, httpCode = response.code))
                    }
                    return response
                }
                if (attempt == maxRetries) {
                    onFailure(ImageRequestFailure(host = host, httpCode = response.code))
                    return response
                }
                onRetry(ImageRequestFailure(host = host, httpCode = response.code))
                response.close()
            } catch (error: IOException) {
                val canceled = chain.call().isCanceled() || error.isCancellation()
                val failure = ImageRequestFailure(
                    host = host,
                    exceptionClass = error.javaClass.simpleName,
                    message = error.message,
                    canceled = canceled
                )
                // Coil cancels the previous request when the reader swaps a thumbnail
                // for the resolved page URL. Retrying that canceled call fails again
                // immediately and used to be logged as a connection loss.
                if (canceled) throw error
                if (attempt == maxRetries) {
                    onFailure(failure)
                    throw error
                }
                lastFailure = error
                onRetry(failure)
            }
            wait(backoffMs(attempt))
            attempt++
        }
        throw lastFailure ?: IOException("Image request failed")
    }

    private fun backoffMs(attempt: Int): Long = 500L shl attempt

    private fun Int.isTransientImageFailure(): Boolean = this == 408 || this == 429 || this in 500..599
}

internal fun IOException.isCancellation(): Boolean {
    if (this is InterruptedIOException) return true
    val text = message.orEmpty()
    return text.equals("Canceled", ignoreCase = true) ||
        text.contains("canceled", ignoreCase = true) ||
        text.contains("Socket closed", ignoreCase = true)
}
