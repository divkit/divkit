package com.yandex.div.runtime.storedvalue

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.DivTypedValue
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.expression.evaluate

@InternalApi
public fun DivTypedValue.toStoredValue(
    name: String,
    resolver: ExpressionResolver,
): StoredValue {
    return when (this) {
        is DivTypedValue.Str -> StoredValue.StringStoredValue(
            name,
            value.value.evaluate(resolver)
        )

        is DivTypedValue.Integer -> StoredValue.IntegerStoredValue(
            name,
            value.value.evaluate(resolver)
        )

        is DivTypedValue.Bool -> StoredValue.BooleanStoredValue(
            name,
            value.value.evaluate(resolver)
        )

        is DivTypedValue.Number -> StoredValue.DoubleStoredValue(
            name,
            value.value.evaluate(resolver)
        )

        is DivTypedValue.Color -> StoredValue.ColorStoredValue(
            name,
            value.value.evaluate(resolver)
        )

        is DivTypedValue.Url -> StoredValue.UrlStoredValue(
            name,
            value.value.evaluate(resolver)
        )

        is DivTypedValue.Array -> StoredValue.ArrayStoredValue(
            name,
            value.value.evaluate(resolver)
        )

        is DivTypedValue.Dict -> StoredValue.DictStoredValue(
            name,
            value.value.evaluate(resolver)
        )
    }
}
