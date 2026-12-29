package com.yandex.div.compose.demo.card

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.json.JsonObject
import com.yandex.div.model.DivData
import com.yandex.div.parser.json.context.DivParsingEnvironment
import com.yandex.div.parser.json.fromJson
import com.yandex.div.parser.json.logger.ParsingErrorLogger

/**
 * Parses a card from the JSON that the DivKit playground and the regression test data have:
 * the card is in `card` of the root object, its templates are in `templates`.
 *
 * @throws CardException if [text] is not such a JSON.
 */
@OptIn(ExperimentalApi::class)
@Suppress("TooGenericExceptionCaught") // Any failure to parse the card is shown in place of the card.
internal fun parseCard(text: String): DivData =
    try {
        val json = JsonObject(text)
        val environment = DivParsingEnvironment(ParsingErrorLogger.LOG)
        json.optObject("templates")?.let(environment::parseTemplates)
        DivData.fromJson(environment, json.getObject("card"))
    } catch (e: RuntimeException) {
        throw CardException("Failed to parse the card: ${e.message}", e)
    }
