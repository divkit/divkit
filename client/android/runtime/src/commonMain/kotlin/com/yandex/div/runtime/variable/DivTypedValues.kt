package com.yandex.div.runtime.variable

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.DivTypedValue
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.expression.evaluate

@InternalApi
public fun DivTypedValue.evaluate(resolver: ExpressionResolver): Any {
    return when (this) {
        is DivTypedValue.Array -> value.value.evaluate(resolver)
        is DivTypedValue.Bool -> value.value.evaluate(resolver)
        is DivTypedValue.Color -> value.value.evaluate(resolver)
        is DivTypedValue.Dict -> value.value.evaluate(resolver)
        is DivTypedValue.Integer -> value.value.evaluate(resolver)
        is DivTypedValue.Number -> value.value.evaluate(resolver)
        is DivTypedValue.Str -> value.value.evaluate(resolver)
        is DivTypedValue.Url -> value.value.evaluate(resolver)
    }
}

@InternalApi
public fun DivTypedValue.evaluateAsPrimitive(resolver: ExpressionResolver): Any {
    return when (this) {
        is DivTypedValue.Color -> value.value.evaluate(resolver).toString()
        is DivTypedValue.Url -> value.value.evaluate(resolver).toString()
        else -> evaluate(resolver)
    }
}
