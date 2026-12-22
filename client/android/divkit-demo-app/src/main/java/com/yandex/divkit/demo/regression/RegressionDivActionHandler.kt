package com.yandex.divkit.demo.regression

import android.net.Uri
import com.yandex.div.DivDataTag
import com.yandex.div.core.DivViewFacade
import com.yandex.div.core.view2.Div2View
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div2.DivAction
import com.yandex.divkit.demo.div.DemoDivActionHandler
import com.yandex.divkit.demo.div.parseToDiv2
import com.yandex.divkit.demo.div.readJsonObject
import com.yandex.divkit.demo.settings.SettingsActionHandler
import com.yandex.divkit.demo.utils.DemoUriHandler
import com.yandex.divkit.demo.utils.setDataByConfig
import com.yandex.divkit.regression.utils.AssetReader
import java.util.UUID

class RegressionDivActionHandler(
    uriHandler: DemoUriHandler,
    private val assetReader: AssetReader
) : DemoDivActionHandler(uriHandler) {
    override fun handleAction(action: DivAction, view: DivViewFacade, resolver: ExpressionResolver): Boolean {
        val url = action.url?.evaluate(resolver)
            ?: return super.handleAction(action, view, resolver)
        if (SettingsActionHandler.handleActionUrl(url)) return true
        if (url.scheme == DIV_DEMO_ACTION_SCHEME) {
            handleDemoActionUrl(url, view)
            return true
        }
        return super.handleAction(action, view, resolver)
    }

    private fun handleDemoActionUrl(url: Uri, view: DivViewFacade) {
        val path = parseSetDataPath(url.host, url::getQueryParameter) ?: return
        if (view !is Div2View) return
        val divData = assetReader.readJsonObject(path).parseToDiv2()
        val dataTag = view.dataTag.takeIf { it != DivDataTag.INVALID }
            ?: DivDataTag(UUID.randomUUID().toString())
        view.setDataByConfig(divData, dataTag, null)
    }
}
