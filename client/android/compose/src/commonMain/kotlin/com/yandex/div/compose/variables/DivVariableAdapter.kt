package com.yandex.div.compose.variables

import com.yandex.div.compose.di.DivLocalScope
import com.yandex.div.compose.expressions.DivComposeExpressionResolver
import com.yandex.div.model.DivVariable
import com.yandex.div.runtime.expression.EvaluationErrorLogger
import com.yandex.div.runtime.variable.PropertyVariableExecutor
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.runtime.variable.toVariable
import dev.zacsweers.metro.Inject

@DivLocalScope
@Inject
internal class DivVariableAdapter(
    private val expressionResolver: DivComposeExpressionResolver,
    private val evaluationErrorLogger: EvaluationErrorLogger,
    private val propertyVariableExecutor: PropertyVariableExecutor
) {

    fun convert(variable: DivVariable): Variable? {
        return variable.toVariable(
            resolver = expressionResolver,
            propertyVariableExecutor = propertyVariableExecutor,
            variableSource = expressionResolver.variableSource,
            logger = evaluationErrorLogger
        )
    }
}
