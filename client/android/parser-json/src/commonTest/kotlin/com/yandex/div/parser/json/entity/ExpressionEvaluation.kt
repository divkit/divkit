package com.yandex.div.parser.json.entity

import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.ExpressionList
import com.yandex.div.runtime.expression.EvaluationErrorLogger
import com.yandex.div.runtime.expression.ExpressionResolverImpl
import com.yandex.div.runtime.expression.ExpressionScope
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.variable.DivVariableController
import kotlin.test.assertEquals

internal fun <T : Any> Expression<T>.evaluate(): T =
    emptyResolver(EvaluationErrorLogger { throw it }).use { evaluate(it) }

internal fun <T : Any> ExpressionList<T>.evaluate(expectedErrors: Int = 0): List<T> {
    val errors = mutableListOf<Exception>()
    val logger = EvaluationErrorLogger { errors.add(it) }
    val values = emptyResolver(logger).use { evaluate(it) }
    assertEquals(expectedErrors, errors.size, errors.toString())
    return values
}

private fun emptyResolver(logger: EvaluationErrorLogger) = ExpressionResolverImpl(
    ExpressionScope(
        variables = DivVariableController().variableSource,
        logger = logger,
    )
)
