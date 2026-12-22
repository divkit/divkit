package com.yandex.div.compose.images

import coil3.network.NetworkRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.DarwinClientEngineConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.plugins.pluginOrNull
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import okio.Buffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ImageHttpClientFactoryTest {

    @Test
    fun `client runs on the Darwin engine with the image loading settings`() {
        ImageHttpClientFactory.create().use { httpClient ->
            assertIs<DarwinClientEngineConfig>(httpClient.engineConfig)
            assertNotNull(httpClient.pluginOrNull(HttpTimeout))
        }
    }

    @Test
    fun `redirect from https to http is followed to the image`() = runBlocking {
        val engine = MockEngine { request ->
            if (request.url.encodedPath == "/redirect") {
                respond(
                    content = "",
                    status = HttpStatusCode.Found,
                    headers = headersOf(HttpHeaders.Location, "http://example.com/image.png"),
                )
            } else {
                respond(IMAGE_BODY)
            }
        }

        val body = engine.load("https://example.com/redirect")

        assertEquals(IMAGE_BODY, body)
        assertEquals(
            listOf("https://example.com/redirect", "http://example.com/image.png"),
            engine.requestHistory.map { it.url.toString() },
        )
    }

    @Test
    fun `engine gets the socket timeout of OkHttp and no request timeout`() = runBlocking {
        val engine = MockEngine { respond(IMAGE_BODY) }

        engine.load("https://example.com/image.png")

        val timeouts = engine.requestHistory.single().getCapabilityOrNull(HttpTimeoutCapability)
        assertEquals(10_000L, timeouts?.socketTimeoutMillis)
        assertNull(timeouts?.requestTimeoutMillis)
    }
}

private const val IMAGE_BODY = "image"

private suspend fun MockEngine.load(url: String): String {
    return HttpClient(this) { configureImageLoading() }.use { httpClient ->
        KtorImageNetworkClient(httpClient).executeRequest(NetworkRequest(url)) { response ->
            assertEquals(200, response.code)
            Buffer().also { response.body?.writeTo(it) }.readUtf8()
        }
    }
}
