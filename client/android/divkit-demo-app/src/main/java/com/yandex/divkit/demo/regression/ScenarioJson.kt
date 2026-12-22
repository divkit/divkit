package com.yandex.divkit.demo.regression

import com.yandex.div.core.json.JsonObject
import com.yandex.div.model.DivData
import com.yandex.div.parser.json.context.DivParsingEnvironment
import com.yandex.div.parser.json.fromJson
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import com.yandex.divkit.demo.div.readJsonObject
import com.yandex.divkit.regression.utils.AssetReader

internal const val DIV_DEMO_ACTION_SCHEME = "div-demo-action"
private const val SET_DATA_HOST = "set_data"
private const val PATH_PARAM = "path"

internal data class ScenarioJson(
    val templatesJson: JsonObject?,
    val cardJson: JsonObject,
)

internal fun AssetReader.readScenarioJson(scenarioPath: String): ScenarioJson {
    val divJson = readJsonObject(scenarioPath)
    return ScenarioJson(
        templatesJson = divJson.optObject("templates"),
        cardJson = divJson.getObject("card"),
    )
}

internal fun parseDivData(templatesJson: JsonObject?, cardJson: JsonObject): DivData {
    val environment = DivParsingEnvironment(ParsingErrorLogger.LOG).apply {
        templatesJson?.let { parseTemplates(it) }
    }
    return DivData.fromJson(environment, cardJson)
}

internal fun parseSetDataPath(host: String?, getQueryParameter: (String) -> String?): String? {
    if (host != SET_DATA_HOST) return null
    val assetName = getQueryParameter(PATH_PARAM) ?: return null
    return "regression_test_data/$assetName"
}
