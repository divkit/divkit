package com.yandex.div.compose.di

import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.expressions.DivComposeExpressionResolver
import com.yandex.div.compose.expressions.ExpressionCache
import com.yandex.div.compose.triggers.DivTriggerStorage
import com.yandex.div.compose.variables.DivVariableAdapter
import com.yandex.div.compose.variables.VariableAndConstantProvider
import com.yandex.div.model.DivAction
import com.yandex.div.runtime.function.FunctionProviderDecorator
import dev.zacsweers.metro.GraphExtension
import dev.zacsweers.metro.Provides

@DivLocalScope
@GraphExtension(
    bindingContainers = [DivLocalModule::class]
)
internal interface DivLocalComponent : DivViewDependencies {

    val actionHandlingContext: DivActionHandlingContext
    val expressionCache: ExpressionCache
    val expressionResolver: DivComposeExpressionResolver
    val functionProvider: FunctionProviderDecorator
    val triggerStorage: DivTriggerStorage
    val variableAdapter: DivVariableAdapter
    val variableProvider: VariableAndConstantProvider

    @GraphExtension.Factory
    interface Builder {
        fun build(
            @Provides functionProvider: FunctionProviderDecorator,
            @Provides variableProvider: VariableAndConstantProvider,
        ): DivLocalComponent
    }
}

internal fun DivLocalComponent.handleActions(
    actions: List<DivAction>,
    source: DivActionSource,
) {
    actionHandler.handle(actionHandlingContext, actions, source)
}
