package com.yandex.divkit.demo.regression

import androidx.compose.runtime.MutableState
import com.yandex.div.compose.actions.DivActionData
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.actions.DivExternalActionHandler
import com.yandex.div.model.DivData
import com.yandex.divkit.regression.utils.AssetReader

class RegressionComposeActionHandler(
    private val assetReader: AssetReader,
    private val divDataState: MutableState<DivData>,
) : DivExternalActionHandler {

    override fun handle(context: DivActionHandlingContext, action: DivActionData) {
        val url = action.url ?: return
        if (url.scheme != DIV_DEMO_ACTION_SCHEME) return
        val path = parseSetDataPath(url.authority, url::getQueryParameter) ?: return
        val (templatesJson, cardJson) = assetReader.readScenarioJson(path)
        divDataState.value = parseDivData(templatesJson, cardJson)
    }
}
