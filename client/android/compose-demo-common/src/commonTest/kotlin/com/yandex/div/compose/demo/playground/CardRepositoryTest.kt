package com.yandex.div.compose.demo.playground

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CardRepositoryTest {

    private val source = CardSource.Url("https://example.com/card.json")

    @Test
    fun `card of the response is loaded`() = runTest {
        val repository = CardRepository(HttpClient(MockEngine { respond("{}") }))

        assertEquals(JsonObject(emptyMap()), repository.load(source))
    }

    @Test
    fun `HTTP error is reported as a failure to load the card`() = runTest {
        val repository = CardRepository(HttpClient(MockEngine { respondError(HttpStatusCode.NotFound) }))

        val failure = assertFailsWith<CardException> { repository.load(source) }

        assertEquals("Failed to load the card: HTTP 404", failure.message)
    }

    @Test
    fun `response that is not a JSON object is reported as a failure to parse the card`() = runTest {
        val repository = CardRepository(HttpClient(MockEngine { respond("[]") }))

        val failure = assertFailsWith<CardException> { repository.load(source) }

        assertTrue(failure.message.orEmpty().startsWith("Failed to parse the card: "))
    }
}
