package com.yandex.div.compose.demo.playground

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.coroutines.cancellation.CancellationException

/**
 * A failure to get a card. The message is shown on the screen of the card.
 */
internal class CardException(message: String, cause: Throwable) : Exception(message, cause)

internal class CardRepository(private val httpClient: HttpClient) {
    /**
     * Gets the JSON of the card of [source]. Fails with [CardException].
     */
    suspend fun load(source: CardSource): JsonObject {
        val text = when (source) {
            is CardSource.Json -> source.text
            is CardSource.Url -> download(source.value)
        }
        return withContext(Dispatchers.Default) { parse(text) }
    }

    @Suppress("TooGenericExceptionCaught") // Any failure to load the card is shown on the screen.
    private suspend fun download(url: String): String =
        try {
            val response = httpClient.get(url)
            check(response.status.isSuccess()) { "HTTP ${response.status.value}" }
            response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw CardException("$LOAD_ERROR: ${e.message ?: e}", e)
        }

    private fun parse(text: String): JsonObject =
        try {
            Json.parseToJsonElement(text).jsonObject
        } catch (e: SerializationException) {
            throw CardException("$PARSE_ERROR: ${e.message}", e)
        } catch (e: IllegalArgumentException) {
            throw CardException("$PARSE_ERROR: ${e.message}", e)
        }
}

private const val LOAD_ERROR = "Failed to load the card"
private const val PARSE_ERROR = "Failed to parse the card"
