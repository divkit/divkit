package com.yandex.div.compose

import com.yandex.div.compose.expressions.DivComposeExpressionResolver
import com.yandex.div.compose.variables.ScopedVariableProvider
import com.yandex.div.compose.variables.VariableAndConstantProvider
import com.yandex.div.evaluable.ScopedStoredValueProvider
import com.yandex.div.evaluable.function.GeneratedBuiltinFunctionProvider
import com.yandex.div.runtime.function.FunctionProviderDecorator
import com.yandex.div.runtime.variable.DivVariableController

internal fun createExpressionResolver(
    reporter: DivReporter = TestReporter(),
    storedValueProvider: ScopedStoredValueProvider = EmptyStoredValuesProvider,
    variableController: DivVariableController = DivVariableController(),
    variableProvider: VariableAndConstantProvider = rootVariableProvider(variableController),
): DivComposeExpressionResolver {
    return DivComposeExpressionResolver(
        functionProvider = FunctionProviderDecorator(GeneratedBuiltinFunctionProvider),
        reporter = reporter,
        storedValueProvider = storedValueProvider,
        variableProvider = variableProvider,
    )
}

internal fun rootVariableProvider(
    variableController: DivVariableController = DivVariableController(),
): ScopedVariableProvider = ScopedVariableProvider(variableController, parent = null)

private object EmptyStoredValuesProvider : ScopedStoredValueProvider {
    override fun get(name: String, scope: String): Any? = null
}
