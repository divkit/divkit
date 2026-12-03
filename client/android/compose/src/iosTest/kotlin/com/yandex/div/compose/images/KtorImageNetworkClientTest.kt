package com.yandex.div.compose.images

import coil3.network.HttpException
import coil3.network.NetworkHeaders
import coil3.network.NetworkRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mergeHeaders
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondOk
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class KtorImageNetworkClientTest {

    @Test
    fun `rejecting a response does not wait for its body`() = runBlocking {
        val engine = MockEngine { respond(ByteChannel(), HttpStatusCode.InternalServerError) }
        HttpClient(engine).use { httpClient ->
            val client = KtorImageNetworkClient(httpClient)
            val request = NetworkRequest("https://example.com/image.png")

            val error = withTimeout(5_000) {
                assertFailsWith<HttpException> {
                    client.executeRequest(request) { response -> throw HttpException(response) }
                }
            }

            assertEquals(500, error.response.code)
        }
    }

    @OptIn(InternalAPI::class)
    @Test
    fun `repeated cookie headers are joined with the cookie separator`() = runBlocking {
        val engine = MockEngine { respondOk() }
        HttpClient(engine).use { httpClient ->
            val headers = NetworkHeaders.Builder()
                .add("Cookie", "first=1")
                .add("Cookie", "second=2")
                .build()
            val request = NetworkRequest("https://example.com/image.png", headers = headers)

            KtorImageNetworkClient(httpClient).executeRequest(request) {}

            val sent = engine.requestHistory.single()
            val merged = buildMap {
                mergeHeaders(sent.headers, sent.body) { name, value -> put(name, value) }
            }
            assertEquals("first=1; second=2", merged[HttpHeaders.Cookie])
        }
    }
}
