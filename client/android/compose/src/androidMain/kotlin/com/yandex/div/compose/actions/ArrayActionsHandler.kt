package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.core.json.JsonArray
import com.yandex.div.model.DivActionArrayInsertValue
import com.yandex.div.model.DivActionArrayRemoveValue
import com.yandex.div.model.DivActionArraySetValue
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.runtime.variable.VariableSource
import com.yandex.div.runtime.variable.evaluateAsPrimitive
import dev.zacsweers.metro.Inject

@Inject
internal class ArrayActionsHandler(
    private val reporter: DivReporter
) {

    fun handle(
        context: DivActionHandlingContext,
        action: DivActionArrayInsertValue,
        scopeId: String?,
    ) {
        val expressionResolver = context.originExpressionResolver
        val variableSource = context.findVariableSource(scopeId) ?: return
        val variableWithValue = getArrayVariable(
            action.variableName.evaluate(expressionResolver),
            variableSource,
        ) ?: return
        val variable = variableWithValue.variable
        val array = variableWithValue.value
        val valueToInsert = action.value.evaluateAsPrimitive(expressionResolver)
        val length = array.length()
        when (val index = action.index?.evaluate(expressionResolver)?.toInt()) {
            null, length ->
                variable.set(array) { add(valueToInsert) }

            in 0 until length ->
                variable.set(array) { add(index, valueToInsert) }

            else -> reporter.reportError(
                "Unable to insert value into ${variable.name}: index ($index) out of bounds"
            )
        }
    }

    fun handle(
        context: DivActionHandlingContext,
        action: DivActionArrayRemoveValue,
        scopeId: String?,
    ) {
        val expressionResolver = context.originExpressionResolver
        val variableSource = context.findVariableSource(scopeId) ?: return
        val variableWithValue = getArrayVariable(
            action.variableName.evaluate(expressionResolver),
            variableSource,
        ) ?: return
        val variable = variableWithValue.variable
        val array = variableWithValue.value
        when (val index = action.index.evaluate(expressionResolver).toInt()) {
            in 0 until array.length() -> variable.set(array) { removeAt(index) }
            else -> reporter.reportError(
                "Unable to remove value from ${variable.name}: index ($index) out of bounds"
            )
        }
    }

    fun handle(
        context: DivActionHandlingContext,
        action: DivActionArraySetValue,
        scopeId: String?,
    ) {
        val expressionResolver = context.originExpressionResolver
        val variableSource = context.findVariableSource(scopeId) ?: return
        val variableWithValue = getArrayVariable(
            action.variableName.evaluate(expressionResolver),
            variableSource,
        ) ?: return
        val variable = variableWithValue.variable
        val array = variableWithValue.value
        when (val index = action.index.evaluate(expressionResolver).toInt()) {
            in 0 until array.length() ->
                variable.set(array) {
                    this[index] = action.value.evaluateAsPrimitive(expressionResolver)
                }

            else -> reporter.reportError(
                "Unable to set value in ${variable.name}: index ($index) out of bounds"
            )
        }
    }

    private fun getArrayVariable(
        variableName: String,
        variableSource: VariableSource
    ): VariableWithValue? {
        val variable = variableSource.getMutableVariable(variableName)
        if (variable == null) {
            reporter.reportError("Unknown variable: $variableName")
            return null
        }

        val arrayVariable = variable as? Variable.ArrayVariable
        val array = arrayVariable?.getValue() as? JsonArray
        if (array == null) {
            reporter.reportError("Variable is not an array variable: $variableName")
            return null
        }

        return VariableWithValue(arrayVariable, array)
    }
}

private class VariableWithValue(
    val variable: Variable.ArrayVariable,
    val value: JsonArray
)

private fun Variable.ArrayVariable.set(array: JsonArray, action: MutableList<Any?>.() -> Unit) {
    val values = MutableList(array.length()) { array.opt(it) }
    values.action()
    set(JsonArray { values.forEach { add(it) } })
}
