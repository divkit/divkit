package com.yandex.div.compose.images

import coil3.network.HttpException
import coil3.network.NetworkHeaders
import coil3.network.NetworkRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class KtorImageNetworkClientTest {

    @Test
    fun `rejecting a response does not wait for its body`() = runBlocking<Unit> {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse()
                    .setResponseCode(500)
                    .setBody("error")
                    .setBodyDelay(2, TimeUnit.SECONDS)
            )
            HttpClient(OkHttp).use { httpClient ->
                val client = KtorImageNetworkClient(httpClient)
                val request = NetworkRequest(server.url("/image.png").toString())

                val error = withTimeout(1_000) {
                    assertFailsWith<HttpException> {
                        client.executeRequest(request) { response ->
                            delay(100)
                            throw HttpException(response)
                        }
                    }
                }

                assertEquals(500, error.response.code)
            }
        }
    }

    @Test
    fun `repeated cookie headers are joined with the cookie separator`() = runBlocking<Unit> {
        MockWebServer().use { server ->
            server.enqueue(MockResponse())
            HttpClient(OkHttp).use { httpClient ->
                val headers = NetworkHeaders.Builder()
                    .add("Cookie", "first=1")
                    .add("Cookie", "second=2")
                    .build()
                val request = NetworkRequest(server.url("/image.png").toString(), headers = headers)

                KtorImageNetworkClient(httpClient).executeRequest(request) {}

                assertEquals("first=1; second=2", server.takeRequest().getHeader("Cookie"))
            }
        }
    }
}
