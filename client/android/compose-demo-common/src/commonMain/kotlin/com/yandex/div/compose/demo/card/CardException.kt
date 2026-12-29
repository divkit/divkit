package com.yandex.div.compose.demo.card

/**
 * A failure to get a card. The message is shown in place of the card.
 */
internal class CardException(message: String, cause: Throwable) : Exception(message, cause)
