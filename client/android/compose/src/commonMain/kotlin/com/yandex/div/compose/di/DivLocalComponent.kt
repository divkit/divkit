package com.yandex.div.compose.di

import com.yandex.div.compose.expressions.DivComposeExpressionResolver
import com.yandex.div.compose.expressions.ExpressionCache
import com.yandex.div.compose.variables.DivVariableAdapter
import com.yandex.div.compose.variables.VariableAndConstantProvider
import com.yandex.div.runtime.function.FunctionProviderDecorator

@DivLocalScope
internal expect interface DivLocalComponent : DivLocalDependencies

internal interface DivLocalDependencies : DivViewDependencies {

    val expressionCache: ExpressionCache
    val expressionResolver: DivComposeExpressionResolver
    val functionProvider: FunctionProviderDecorator
    val variableAdapter: DivVariableAdapter
    val variableProvider: VariableAndConstantProvider
}
