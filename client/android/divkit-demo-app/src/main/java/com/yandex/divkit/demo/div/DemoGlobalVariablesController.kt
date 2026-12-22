package com.yandex.divkit.demo.div

import android.net.Uri
import androidx.annotation.MainThread
import com.yandex.div.core.expression.variables.DivVariableController
import com.yandex.div.core.expression.variables.DivVariablesParser
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.json.asJsonArray
import com.yandex.div.core.json.asJsonObject
import com.yandex.div.core.json.asOrgJsonArray
import com.yandex.div.core.json.asOrgJsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.core.type.toAndroidUri
import com.yandex.div.data.Variable
import com.yandex.div.json.ParsingErrorLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import com.yandex.div.runtime.variable.DivVariableController as ComposeVariableController
import com.yandex.div.runtime.variable.Variable as ComposeVariable

/** Only the active renderer writes host values. New declarations always go through the View controller. */
class DemoGlobalVariablesController(
    private val view: DivVariableController,
    private val compose: ComposeVariableController,
) {
    private var composeActive = false

    @MainThread
    fun selectRenderer(useCompose: Boolean) {
        if (composeActive == useCompose) return

        if (useCompose) {
            val variables = view.captureAllVariables().map { it.toComposeVariable() }
            compose.replaceAll(*variables.toTypedArray())
        } else {
            for (variable in compose.captureAllVariables()) {
                view.get(variable.name)?.setValueDirectly(variable.viewValue())
            }
        }
        composeActive = useCompose
    }

    @MainThread
    fun loadDocumentVariables(document: JSONObject) {
        val variables = document.optJSONArray("variables") ?: return
        applyVariables(DivVariablesParser.parse(variables, ParsingErrorLogger.ASSERT))
    }

    @MainThread
    suspend fun updateVariables(json: JSONObject, logger: ParsingErrorLogger) {
        val variables = withContext(Dispatchers.IO) {
            DivVariablesParser.parse(json.getJSONArray("variables"), logger)
        }
        applyVariables(variables)
    }

    private fun applyVariables(variables: List<Variable>) {
        view.putOrUpdate(*variables.toTypedArray())
        if (composeActive) {
            compose.putOrUpdate(*variables.map { it.toComposeVariable() }.toTypedArray())
        }
    }
}

private fun Variable.toComposeVariable(): ComposeVariable = when (val value = getValue()) {
    is String -> ComposeVariable.StringVariable(name, value)
    is Long -> ComposeVariable.IntegerVariable(name, value)
    is Boolean -> ComposeVariable.BooleanVariable(name, value)
    is Double -> ComposeVariable.DoubleVariable(name, value)
    is Color -> ComposeVariable.ColorVariable(name, value)
    is Uri -> ComposeVariable.UrlVariable(name, Url.createUnchecked(value.toString()))
    is JSONArray -> ComposeVariable.ArrayVariable(name, value.asJsonArray())
    is JSONObject -> ComposeVariable.DictVariable(name, value.asJsonObject())
    else -> error("Unsupported host variable '$name'")
}

private fun ComposeVariable.viewValue(): Any = when (val value = getValue()) {
    is Url -> value.toAndroidUri()
    is JsonArray -> value.asOrgJsonArray()
    is JsonObject -> value.asOrgJsonObject()
    else -> value
}
