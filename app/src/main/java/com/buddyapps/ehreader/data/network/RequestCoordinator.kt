package com.buddyapps.ehreader.data.network

import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

data class HttpResponseData(
    val code: Int,
    val body: String,
    val finalUrl: String,
    val contentType: String
)

@Singleton
class RequestCoordinator @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    private val concurrencySemaphore = Semaphore(MAX_CONCURRENT_REQUESTS)

    suspend fun getHtml(
        url: String,
        referer: String? = null
    ): HttpResponseData = executeWithBackoff {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", REALISTIC_USER_AGENT)
            .header("Accept", ACCEPT_HTML)
            .header("Accept-Language", "pt-BR,pt;q=0.9,en-US;q=0.8,en;q=0.7")
            .apply {
                if (!referer.isNullOrBlank()) {
                    header("Referer", referer)
                }
            }
            .get()
            .build()
        performCall(request)
    }

    suspend fun postForm(
        url: String,
        body: RequestBody,
        referer: String? = null,
        origin: String? = null
    ): HttpResponseData = executeWithBackoff {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", REALISTIC_USER_AGENT)
            .header("Accept", ACCEPT_HTML)
            .header("Accept-Language", "pt-BR,pt;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("Upgrade-Insecure-Requests", "1")
            .apply {
                if (!referer.isNullOrBlank()) {
                    header("Referer", referer)
                }
                if (!origin.isNullOrBlank()) {
                    header("Origin", origin)
                }
            }
            .post(body)
            .build()
        performCall(request)
    }

    private suspend fun executeWithBackoff(
        block: suspend () -> HttpResponseData
    ): HttpResponseData {
        var attempt = 0
        var lastError: SourceException? = null

        while (attempt < MAX_ATTEMPTS) {
            try {
                return concurrencySemaphore.withPermit {
                    block()
                }
            } catch (e: SourceException) {
                lastError = e
                val retryable = e.error is SourceError.Timeout ||
                    (e.error is SourceError.ServiceUnavailable && e.error.code != 503)
                if (!retryable || attempt == MAX_ATTEMPTS - 1) {
                    throw e
                }
                delay(BASE_BACKOFF_MS * (1L shl attempt))
                attempt++
            }
        }
        throw lastError ?: SourceException(SourceError.Unknown("Falha desconhecida na requisição"))
    }

    private suspend fun performCall(request: Request): HttpResponseData =
        withContext(Dispatchers.IO) {
            try {
                okHttpClient.newCall(request).execute().use { response ->
                    val code = response.code
                    val contentType = response.header("Content-Type").orEmpty()
                    val bodyBytes = response.body?.bytes() ?: ByteArray(0)
                    val bodyText = bodyBytes.toString(Charsets.UTF_8)

                    when (code) {
                        429 -> throw SourceException(
                            SourceError.RateLimited(
                                retryAfterSeconds = response.header("Retry-After")?.toIntOrNull() ?: 30,
                                detail = "HTTP 429"
                            )
                        )
                        503 -> throw SourceException(SourceError.ServiceUnavailable(503))
                        500, 502, 504 -> throw SourceException(SourceError.ServiceUnavailable(code))
                        403 -> throw SourceException(SourceError.Blocked("HTTP 403"))
                    }

                    // Sad panda or binary image returned on ExHentai when unauthenticated
                    if (contentType.startsWith("image/", ignoreCase = true)) {
                        throw SourceException(SourceError.AuthRequired, "Resposta de bloqueio (Sad Panda)")
                    }

                    HttpResponseData(
                        code = code,
                        body = bodyText,
                        finalUrl = response.request.url.toString(),
                        contentType = contentType
                    )
                }
            } catch (e: SourceException) {
                throw e
            } catch (e: SocketTimeoutException) {
                throw SourceException(SourceError.Timeout, "Tempo limite excedido", e)
            } catch (e: UnknownHostException) {
                throw SourceException(SourceError.Offline, "Sem conexão com a internet", e)
            } catch (e: ConnectException) {
                throw SourceException(SourceError.Offline, "Não foi possível conectar", e)
            } catch (e: NoRouteToHostException) {
                throw SourceException(SourceError.Offline, "Sem rota de rede", e)
            } catch (e: IOException) {
                throw SourceException(SourceError.Unknown(e.message.orEmpty()), e.message.orEmpty(), e)
            }
        }

    companion object {
        const val REALISTIC_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Mobile Safari/537.36"
        private const val ACCEPT_HTML =
            "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8"
        private const val MAX_CONCURRENT_REQUESTS = 3
        private const val MAX_ATTEMPTS = 3
        private const val BASE_BACKOFF_MS = 700L
    }
}
