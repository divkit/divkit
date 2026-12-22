package com.yandex.divkit.demo.div

import androidx.annotation.MainThread
import androidx.annotation.WorkerThread
import com.yandex.div.core.expression.variables.DivVariableController
import com.yandex.div.core.expression.variables.DivVariablesParser
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.json.asOrgJsonArray
import com.yandex.div.core.json.asOrgJsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.core.type.toAndroidUri
import com.yandex.div.data.Variable
import com.yandex.div.internal.variables.variableValueToEvaluableValue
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
                view.get(variable.name)?.setValueDirectly(toViewVariableValue(variable.getValue()))
            }
        }
        composeActive = useCompose
    }

    @MainThread
    fun updateVariables(variables: List<Variable>) {
        if (variables.isEmpty()) return
        view.putOrUpdate(*variables.toTypedArray())
        if (composeActive) {
            compose.putOrUpdate(*variables.map { it.toComposeVariable() }.toTypedArray())
        }
    }
}

@WorkerThread
internal fun JsonObject.parseDocumentVariables(): List<Variable> =
    optArray("variables")?.parseVariables().orEmpty()

@WorkerThread
internal fun JsonArray.parseVariables(): List<Variable> =
    DivVariablesParser.parse(this) { throw it }

private fun Variable.toComposeVariable(): ComposeVariable {
    return when (val value = getValue().variableValueToEvaluableValue()) {
        is String -> ComposeVariable.StringVariable(name, value)
        is Long -> ComposeVariable.IntegerVariable(name, value)
        is Boolean -> ComposeVariable.BooleanVariable(name, value)
        is Double -> ComposeVariable.DoubleVariable(name, value)
        is Color -> ComposeVariable.ColorVariable(name, value)
        is Url -> ComposeVariable.UrlVariable(name, value)
        is JsonArray -> ComposeVariable.ArrayVariable(name, value)
        is JsonObject -> ComposeVariable.DictVariable(name, value)
        else -> error("Unsupported host variable '$name'")
    }
}

internal fun toViewVariableValue(value: Any): Any = when (value) {
    is Url -> value.toAndroidUri()
    is JsonArray -> value.asOrgJsonArray()
    is JsonObject -> value.asOrgJsonObject()
    else -> value
}
