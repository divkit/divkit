package com.yandex.div.compose.demo.card

import com.yandex.div.model.DivData
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

internal class CardRepository(private val httpClient: HttpClient) {
    /**
     * Gets the card of [source]. Fails with [CardException].
     */
    suspend fun load(source: CardSource): DivData {
        val text = when (source) {
            is CardSource.Json -> source.text
            is CardSource.Url -> download(source.value)
        }
        return withContext(Dispatchers.Default) { parseCard(text) }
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
}

private const val LOAD_ERROR = "Failed to load the card"
