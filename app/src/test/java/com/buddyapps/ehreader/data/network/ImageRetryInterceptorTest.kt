package com.buddyapps.ehreader.data.network

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ImageRetryInterceptorTest {
    private lateinit var server: MockWebServer

    @Before fun setUp() { server = MockWebServer().apply { start() } }
    @After fun tearDown() { server.shutdown() }

    @Test fun retriesTransientCdnFailureAndReturnsImage() {
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "image/webp").setBody("image"))
        val client = OkHttpClient.Builder().addInterceptor(ImageRetryInterceptor(wait = {})).build()

        client.newCall(Request.Builder().url(server.url("/cover.webp")).build()).execute().use { response ->
            assertEquals(200, response.code)
            assertEquals("image", response.body?.string())
        }
        assertEquals(2, server.requestCount)
    }

    @Test fun doesNotRetryCanceledCalls() {
        server.enqueue(MockResponse().setBodyDelay(2, java.util.concurrent.TimeUnit.SECONDS).setBody("image"))
        val client = OkHttpClient.Builder().addInterceptor(ImageRetryInterceptor(wait = {})).build()
        val call = client.newCall(Request.Builder().url(server.url("/page.jpg")).build())
        val worker = Thread { runCatching { call.execute().close() } }
        worker.start()
        Thread.sleep(150)
        call.cancel()
        worker.join(2_000)
        assertEquals(1, server.requestCount)
    }

    @Test fun reportsHostAndExceptionWhenConnectionFails() {
        val failures = mutableListOf<com.buddyapps.ehreader.data.network.ImageRequestFailure>()
        server.shutdown()
        val client = OkHttpClient.Builder()
            .addInterceptor(ImageRetryInterceptor(maxRetries = 0, wait = {}, onFailure = { failures += it }))
            .build()
        runCatching { client.newCall(Request.Builder().url(server.url("/missing.jpg")).build()).execute() }
        assertEquals(1, failures.size)
        assertEquals(server.hostName, failures.single().host)
        assertEquals(false, failures.single().canceled)
        org.junit.Assert.assertFalse(failures.single().exceptionClass.isNullOrBlank())
    }

    @Test fun doesNotRetryPermanentFailure() {
        server.enqueue(MockResponse().setResponseCode(403))
        val client = OkHttpClient.Builder().addInterceptor(ImageRetryInterceptor(wait = {})).build()

        client.newCall(Request.Builder().url(server.url("/cover.webp")).build()).execute().use { response ->
            assertEquals(403, response.code)
        }
        assertEquals(1, server.requestCount)
    }
}
