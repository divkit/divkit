package com.yandex.div.runtime.variable

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.DivVariable
import com.yandex.div.model.PropertyVariable
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.value.ExpressionValueConversion
import com.yandex.div.runtime.expression.EvaluationException
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.expression.EvaluationErrorLogger
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.expression.getVariableNames

private const val PROPERTY_VARIABLE_GET_KEY = "get"

@InternalApi
public fun DivVariable.toVariable(
    resolver: ExpressionResolver,
    variableSource: VariableSource,
    propertyVariableExecutor: PropertyVariableExecutor,
    logger: EvaluationErrorLogger,
): Variable? {
    return when (this) {
        is DivVariable.Bool -> Variable.BooleanVariable(value.name, value.value.evaluate(resolver))
        is DivVariable.Integer -> Variable.IntegerVariable(
            value.name,
            value.value.evaluate(resolver)
        )
        is DivVariable.Number -> Variable.DoubleVariable(value.name, value.value.evaluate(resolver))
        is DivVariable.Str -> Variable.StringVariable(value.name, value.value.evaluate(resolver))
        is DivVariable.Color -> Variable.ColorVariable(value.name, value.value.evaluate(resolver))
        is DivVariable.Url -> Variable.UrlVariable(
            value.name,
            value.value.evaluate(resolver),
            acceptsRawUrlReferences = value.acceptsRawUrlReferences,
        )
        is DivVariable.Dict -> Variable.DictVariable(value.name, value.value.evaluate(resolver))
        is DivVariable.Array -> Variable.ArrayVariable(value.name, value.value.evaluate(resolver))
        is DivVariable.Property -> value.toVariable(resolver, variableSource, propertyVariableExecutor, logger)
    }
}

@InternalApi
public fun PropertyVariable.parseGet(
    resolver: ExpressionResolver,
    variableSource: VariableSource,
    logger: EvaluationErrorLogger,
): Expression<*>? {
    val expression = try {
        readTypedExpression(
            get.rawValue as String,
            PROPERTY_VARIABLE_GET_KEY,
            valueType,
            valueConversion = valueConversion,
        )
    } catch (e: EvaluationException) {
        logger.logError(e)
        return null
    }

    if (expression.hasCycle(name, resolver, variableSource, logger, mutableSetOf())) {
        logger.logError(
            IllegalArgumentException(
                "Property variable '$name' has cycle in '$PROPERTY_VARIABLE_GET_KEY' expression."
            )
        )
        return null
    }
    return expression
}

@InternalApi
public val DivVariable.name: String
    get() {
        return when (this) {
            is DivVariable.Bool -> value.name
            is DivVariable.Integer -> value.name
            is DivVariable.Number -> value.name
            is DivVariable.Str -> value.name
            is DivVariable.Color -> value.name
            is DivVariable.Url -> value.name
            is DivVariable.Dict -> value.name
            is DivVariable.Array -> value.name
            is DivVariable.Property -> value.name
        }
    }

private fun PropertyVariable.toVariable(
    resolver: ExpressionResolver,
    variableSource: VariableSource,
    propertyVariableExecutor: PropertyVariableExecutor,
    logger: EvaluationErrorLogger,
): Variable.PropertyVariable? {
    val getExpression = parseGet(resolver, variableSource, logger) ?: return null
    val delegate = PropertyDelegate(
        name,
        valueType,
        getExpression,
        set,
        newValueVariableName,
        propertyVariableExecutor,
        urlParser = valueConversion.propertyUrlParser,
    )
    return Variable.PropertyVariable(name, valueType, delegate)
}

private val PropertyVariable.valueConversion: ExpressionValueConversion
    get() = (get as? MutableExpression<*, *>)?.valueConversion ?: ExpressionValueConversion.DEFAULT

private fun Expression<*>.hasCycle(
    propertyName: String,
    resolver: ExpressionResolver,
    variableSource: VariableSource,
    logger: EvaluationErrorLogger,
    visited: MutableSet<Variable.PropertyVariable>,
): Boolean {
    val mutableExpression = this as? MutableExpression<*, *> ?: return false
    val variableNames = mutableExpression.getVariableNames(resolver, logger)
    if (variableNames.contains(propertyName)) return true
    return variableNames.any { name ->
        val variable = variableSource.getMutableVariable(name) as? Variable.PropertyVariable
        variable != null && visited.add(variable) &&
            variable.getExpression.hasCycle(propertyName, resolver, variableSource, logger, visited)
    }
}
