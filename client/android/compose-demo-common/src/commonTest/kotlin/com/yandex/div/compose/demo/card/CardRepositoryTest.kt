package com.yandex.div.compose.demo.card

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CardRepositoryTest {

    private val source = CardSource.Url("https://example.com/card.json")

    @Test
    fun `card of the response is loaded`() = runTest {
        val repository = CardRepository(HttpClient(MockEngine { respond(CARD) }))

        assertEquals("card", repository.load(source).logId)
    }

    @Test
    fun `HTTP error is reported as a failure to load the card`() = runTest {
        val repository = CardRepository(HttpClient(MockEngine { respondError(HttpStatusCode.NotFound) }))

        val failure = assertFailsWith<CardException> { repository.load(source) }

        assertEquals("Failed to load the card: HTTP 404", failure.message)
    }

    @Test
    fun `response that is not a card is reported as a failure to parse the card`() = runTest {
        val repository = CardRepository(HttpClient(MockEngine { respond("[]") }))

        val failure = assertFailsWith<CardException> { repository.load(source) }

        assertTrue(failure.message.orEmpty().startsWith("Failed to parse the card: "))
    }
}

private const val CARD = """
    {
      "card": {
        "log_id": "card",
        "states": [
          { "state_id": 0, "div": { "type": "text", "text": "Hello" } }
        ]
      }
    }
"""
