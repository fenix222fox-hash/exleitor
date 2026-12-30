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
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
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
    private val okHttpClient: OkHttpClient,
    private val diagnostics: com.buddyapps.ehreader.data.diagnostics.DiagnosticLogger? = null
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
                    (e.error is SourceError.ServiceUnavailable && e.error.code in RETRYABLE_HTTP_CODES) ||
                    e.error is SourceError.RateLimited
                if (!retryable || attempt == MAX_ATTEMPTS - 1) throw e
                val waitMs = when (val error = e.error) {
                    is SourceError.RateLimited -> error.retryAfterSeconds.coerceIn(1, MAX_RETRY_AFTER_SECONDS) * 1000L
                    else -> BASE_BACKOFF_MS * (1L shl attempt)
                }
                delay(waitMs)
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
                    when (code) {
                        429 -> throw SourceException(SourceError.RateLimited(parseRetryAfter(response.header("Retry-After")), "HTTP 429"))
                        401 -> throw SourceException(SourceError.AuthRequired, "HTTP 401")
                        403 -> throw SourceException(SourceError.Blocked("HTTP 403"))
                        404, 410 -> throw SourceException(SourceError.Unknown("Conteúdo não encontrado (HTTP $code)"))
                        500, 502, 503, 504 -> throw SourceException(SourceError.ServiceUnavailable(code))
                    }
                    if (code !in 200..299) {
                        throw SourceException(SourceError.Unknown("Resposta HTTP inesperada: $code"))
                    }
                    val finalUrl = response.request.url
                    val expectedHosts = setOf("e-hentai.org", "www.e-hentai.org", "exhentai.org", "forums.e-hentai.org")
                    if (request.url.host in expectedHosts && finalUrl.host !in expectedHosts) {
                        throw SourceException(SourceError.Unknown("Redirecionamento para domínio inesperado"))
                    }
                    val requestedLogin = request.url.encodedPath.contains("login", ignoreCase = true) ||
                        request.url.encodedQuery.orEmpty().contains("act=Login", ignoreCase = true)
                    val redirectedToChallenge = finalUrl.encodedPath.contains("captcha", ignoreCase = true) ||
                        (!requestedLogin && finalUrl.encodedPath.contains("login", ignoreCase = true)) ||
                        (!requestedLogin && finalUrl.encodedQuery.orEmpty().contains("act=Login", ignoreCase = true))
                    if (redirectedToChallenge) {
                        throw SourceException(SourceError.AuthRequired, "Redirecionado para login ou verificação")
                    }
                    val body = response.body
                    if (body != null && body.contentLength() > MAX_RESPONSE_BYTES) {
                        throw SourceException(SourceError.Unknown("Resposta excedeu o limite permitido"))
                    }
                    val bytes = body?.byteStream()?.use { input ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > MAX_RESPONSE_BYTES) throw SourceException(SourceError.Unknown("Resposta excedeu o limite permitido"))
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    } ?: ByteArray(0)
                    val charset = body?.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
                    val bodyText = bytes.toString(charset)

                    // Sad panda or binary image returned on ExHentai when unauthenticated
                    if (contentType.startsWith("image/", ignoreCase = true)) {
                        throw SourceException(SourceError.AuthRequired, "Resposta de bloqueio (Sad Panda)")
                    }

                    HttpResponseData(
                        code = code,
                        body = bodyText,
                        finalUrl = finalUrl.toString(),
                        contentType = contentType
                    )
                }
            } catch (e: SourceException) {
                diagnostics?.event("network", "request failed host=${request.url.host} path=${request.url.encodedPath} error=${e.error::class.simpleName}")
                throw e
            } catch (e: SocketTimeoutException) {
                diagnostics?.event("network", "timeout host=${request.url.host} path=${request.url.encodedPath}")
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

    private fun parseRetryAfter(value: String?): Int {
        value?.trim()?.toLongOrNull()?.let { return it.coerceIn(1L, MAX_RETRY_AFTER_SECONDS.toLong()).toInt() }
        val date = value?.let { runCatching { ZonedDateTime.parse(it, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant() }.getOrNull() }
        return date?.let { ((it.toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(1000L) / 1000L).coerceAtMost(MAX_RETRY_AFTER_SECONDS.toLong()).toInt() } ?: 30
    }

    companion object {
        const val REALISTIC_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Mobile Safari/537.36"
        private const val ACCEPT_HTML =
            "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8"
        private const val MAX_CONCURRENT_REQUESTS = 3
        private const val MAX_ATTEMPTS = 3
        private const val BASE_BACKOFF_MS = 700L
        private const val MAX_RETRY_AFTER_SECONDS = 300
        private const val MAX_RESPONSE_BYTES = 8 * 1024 * 1024
        private val RETRYABLE_HTTP_CODES = setOf(500, 502, 503, 504)
    }
}
