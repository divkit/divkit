package com.yandex.div.runtime.variable

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.evaluable.types.DateTime
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivEvaluableType
import com.yandex.div.model.expression.Expression

@InternalApi
public class PropertyDelegate internal constructor(
    private val variableName: String,
    private val valueType: DivEvaluableType,
    public val getExpression: Expression<*>,
    private val setActions: List<DivAction>?,
    private val newValueVarName: String,
    private val executor: PropertyVariableExecutor,
    private val urlParser: (String) -> Url,
) {
    public constructor(
        variableName: String,
        valueType: DivEvaluableType,
        getExpression: Expression<*>,
        setActions: List<DivAction>?,
        newValueVarName: String,
        executor: PropertyVariableExecutor,
    ) : this(variableName, valueType, getExpression, setActions, newValueVarName, executor, Url::create)

    private var subscription: AutoCloseable? = null

    public fun get(): Any = executor.evaluate(getExpression)

    public fun set(value: Any) {
        val actions = setActions
        if (actions.isNullOrEmpty()) {
            throw VariableMutationException(
                "Cannot set property. No setters provided. Name: '$variableName'"
            )
        }

        val newValue = try {
            when (valueType) {
                DivEvaluableType.STRING -> value as String
                DivEvaluableType.INTEGER -> (value as Number).toLong()
                DivEvaluableType.NUMBER -> (value as Number).toDouble()
                DivEvaluableType.BOOLEAN -> value as Boolean
                DivEvaluableType.URL -> value as Url
                DivEvaluableType.COLOR -> value as Color
                DivEvaluableType.DICT -> value as JsonObject
                DivEvaluableType.ARRAY -> value as JsonArray
                DivEvaluableType.DATETIME -> value as DateTime
            }
        } catch (e: ClassCastException) {
            throw VariableMutationException(
                "Unable to set value with type ${value::class.simpleName} " +
                    "to variable '$variableName'",
                e
            )
        }

        executor.performSet(variableName, newValueVarName, actions, newValue)
    }

    public fun set(value: String) {
        val newValue = when (valueType) {
            DivEvaluableType.STRING -> value
            DivEvaluableType.INTEGER -> value.parseAsLong()
            DivEvaluableType.NUMBER -> value.parseAsDouble()
            DivEvaluableType.BOOLEAN -> value.parseAsBoolean()
            DivEvaluableType.URL -> value.parseAsUrl(urlParser)
            DivEvaluableType.COLOR -> value.parseAsColor()
            DivEvaluableType.DICT -> value.parseAsJsonObject()
            DivEvaluableType.ARRAY -> value.parseAsJsonArray()
            DivEvaluableType.DATETIME ->
                throw VariableMutationException(
                    "DateTime variables mutation from string is not supported."
                )
        }
        set(newValue)
    }

    public fun observe(onChangeCallback: () -> Unit) {
        subscription = executor.observe(getExpression, onChangeCallback)
    }

    public fun release() {
        subscription?.close()
        subscription = null
    }

    public fun copy(
        getExpression: Expression<*>,
        setActions: List<DivAction>?,
        newValueVarName: String,
    ): PropertyDelegate = PropertyDelegate(
        variableName = variableName,
        valueType = valueType,
        getExpression = getExpression,
        setActions = setActions,
        newValueVarName = newValueVarName,
        executor = executor,
        urlParser = urlParser,
    )
}
