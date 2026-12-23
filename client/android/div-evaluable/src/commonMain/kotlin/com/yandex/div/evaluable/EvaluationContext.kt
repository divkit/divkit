package com.yandex.div.evaluable

import com.yandex.div.core.annotations.InternalApi

public class EvaluationContext(
    public val variableProvider: VariableProvider,
    public val storedValueProvider: StoredValueProvider,
    public val functionProvider: FunctionProvider,
    public val warningSender: WarningSender
) {
    @InternalApi
    public fun copy(variableProvider: VariableProvider): EvaluationContext {
        return EvaluationContext(
            variableProvider = variableProvider,
            storedValueProvider = storedValueProvider,
            functionProvider = functionProvider,
            warningSender = warningSender
        )
    }
}
