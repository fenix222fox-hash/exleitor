package com.buddyapps.ehreader.data.network

import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class RequestCoordinatorTest {
    @Test fun mapsUnauthorizedAndNotFoundStatusesToErrors() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(401))
            server.enqueue(MockResponse().setResponseCode(404))
            val coordinator = RequestCoordinator(OkHttpClient())
            val auth = runCatching { coordinator.getHtml(server.url("/").toString()) }.exceptionOrNull() as SourceException
            val missing = runCatching { coordinator.getHtml(server.url("/").toString()) }.exceptionOrNull() as SourceException
            assertEquals(SourceError.AuthRequired, auth.error)
            assertTrue(missing.error is SourceError.Unknown)
        }
    }

    @Test fun retries429UsingRetryAfterAndRetries503() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(429).addHeader("Retry-After", "1"))
            server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
            val coordinator = RequestCoordinator(OkHttpClient())
            val started = System.nanoTime()
            assertEquals("ok", coordinator.getHtml(server.url("/").toString()).body)
            assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started) >= 900)
            assertEquals(2, server.requestCount)

            server.enqueue(MockResponse().setResponseCode(503))
            server.enqueue(MockResponse().setResponseCode(503))
            server.enqueue(MockResponse().setResponseCode(503))
            val error = runCatching { coordinator.getHtml(server.url("/").toString()) }.exceptionOrNull() as SourceException
            assertEquals(SourceError.ServiceUnavailable(503), error.error)
            assertEquals(5, server.requestCount)
        }
    }

    @Test fun rejectsRedirectToLoginPage() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(302).addHeader("Location", "/login"))
            server.enqueue(MockResponse().setResponseCode(200).setBody("login"))
            val coordinator = RequestCoordinator(OkHttpClient())
            val error = runCatching { coordinator.getHtml(server.url("/gallery").toString()) }.exceptionOrNull() as SourceException
            assertEquals(SourceError.AuthRequired, error.error)
        }
    }
}
