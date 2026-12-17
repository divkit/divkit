package com.yandex.div.compose.demo.playground

internal sealed interface CardSource {
    data class Url(val value: String) : CardSource
    data class Json(val text: String) : CardSource
}

/**
 * Tells a link from a JSON by the look of [input] without parsing it: a JSON is parsed when the card is loaded,
 * so that its errors are shown on the screen of the card.
 */
internal fun parseCardSource(input: String): CardSource? {
    val text = input.trim()
    return when {
        UrlRegex.matches(text) -> CardSource.Url(text)
        text.startsWith("{") -> CardSource.Json(text)
        else -> null
    }
}

private val UrlRegex = Regex("https?://\\S+", RegexOption.IGNORE_CASE)
