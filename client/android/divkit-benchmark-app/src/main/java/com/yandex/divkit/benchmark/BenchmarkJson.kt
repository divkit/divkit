package com.yandex.divkit.benchmark

import com.yandex.div.core.json.JsonObject
import com.yandex.div.model.DivData
import com.yandex.div.parser.json.context.DivParsingEnvironment
import com.yandex.div.parser.json.fromJson
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import com.yandex.divkit.regression.utils.AssetReader

internal fun AssetReader.readJsonObject(assetName: String): JsonObject = JsonObject(readString(assetName))

internal fun JsonObject.parseAsDivData(logger: ParsingErrorLogger): DivData {
    val environment = DivParsingEnvironment(logger)
    optObject("templates")?.let(environment::parseTemplates)
    return DivData.fromJson(environment, getObject("card"))
}
