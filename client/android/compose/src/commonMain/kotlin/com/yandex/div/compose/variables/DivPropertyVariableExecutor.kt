package com.yandex.div.compose.variables

import com.yandex.div.compose.actions.DivActionHandler
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.di.DivLocalScope
import com.yandex.div.compose.expressions.DivComposeExpressionResolver
import com.yandex.div.model.DivAction
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.expression.observe
import com.yandex.div.runtime.variable.PropertyVariableExecutor
import dev.zacsweers.metro.Inject

@DivLocalScope
@Inject
internal class DivPropertyVariableExecutor(
    private val actionHandler: Lazy<DivActionHandler>,
    private val actionHandlingContext: DivActionHandlingContext,
    private val expressionResolver: DivComposeExpressionResolver,
) : PropertyVariableExecutor {

    override fun evaluate(getExpression: Expression<*>) = getExpression.evaluate(expressionResolver)

    override fun observe(getExpression: Expression<*>, onChange: () -> Unit): AutoCloseable {
        return getExpression.observe(expressionResolver) { onChange() }
    }

    override fun performSet(
        propertyName: String,
        newValueVarName: String,
        actions: List<DivAction>,
        newValue: Any,
    ) {
        actionHandler.value.handle(
            context = actionHandlingContext.wrap(
                expressionResolver.withPropertyNewValueVariable(
                    variableName = newValueVarName,
                    value = newValue,
                ),
            ),
            actions = actions,
            source = DivActionSource.PROPERTY,
        )
    }
}
