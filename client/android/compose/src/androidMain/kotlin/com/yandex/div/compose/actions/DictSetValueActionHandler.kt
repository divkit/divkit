package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.core.json.JsonObject
import com.yandex.div.model.DivActionDictSetValue
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.runtime.variable.evaluateAsPrimitive
import dev.zacsweers.metro.Inject

@Inject
internal class DictSetValueActionHandler(
    private val reporter: DivReporter
) {

    fun handle(
        context: DivActionHandlingContext,
        action: DivActionDictSetValue,
        scopeId: String?,
    ) {
        val expressionResolver = context.originExpressionResolver
        val variableName = action.variableName.evaluate(expressionResolver)
        val variableSource = context.findVariableSource(scopeId) ?: return
        val variable = variableSource.getMutableVariable(variableName)
        if (variable == null) {
            reporter.reportError("Unknown variable: $variableName")
            return
        }

        val dictVariable = variable as? Variable.DictVariable
        val dict = dictVariable?.getValue() as? JsonObject
        if (dict == null) {
            reporter.reportError("Variable is not a dict variable: $variableName")
            return
        }

        val key = action.key.evaluate(expressionResolver)
        val newValue = action.value?.evaluateAsPrimitive(expressionResolver)
        val newDict = dict.modify {
            if (newValue == null) remove(key) else put(key, newValue)
        }
        dictVariable.set(newDict)
    }
}
