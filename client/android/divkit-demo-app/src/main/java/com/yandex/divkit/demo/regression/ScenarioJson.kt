package com.yandex.divkit.demo.regression

import com.yandex.div.core.json.asJsonObject
import com.yandex.div.model.DivData
import com.yandex.div.parser.json.context.DivParsingEnvironment
import com.yandex.div.parser.json.fromJson
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import com.yandex.divkit.regression.utils.AssetReader
import org.json.JSONObject

internal const val DIV_DEMO_ACTION_SCHEME = "div-demo-action"
private const val SET_DATA_HOST = "set_data"
private const val PATH_PARAM = "path"

internal data class ScenarioJson(
    val templatesJson: JSONObject?,
    val cardJson: JSONObject,
)

internal fun AssetReader.readScenarioJson(scenarioPath: String): ScenarioJson {
    val divJson = readJson(scenarioPath)
    return ScenarioJson(
        templatesJson = divJson.optJSONObject("templates"),
        cardJson = divJson.getJSONObject("card"),
    )
}

internal fun parseDivData(templatesJson: JSONObject?, cardJson: JSONObject): DivData {
    val environment = DivParsingEnvironment(ParsingErrorLogger.LOG).apply {
        if (templatesJson != null) parseTemplates(templatesJson.asJsonObject())
    }
    return DivData.fromJson(environment, cardJson.asJsonObject())
}

internal fun parseSetDataPath(host: String?, getQueryParameter: (String) -> String?): String? {
    if (host != SET_DATA_HOST) return null
    val assetName = getQueryParameter(PATH_PARAM) ?: return null
    return "regression_test_data/$assetName"
}
