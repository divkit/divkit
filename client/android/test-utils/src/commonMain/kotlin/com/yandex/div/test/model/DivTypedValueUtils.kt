package com.yandex.div.test.model

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Url
import com.yandex.div.model.ArrayValue
import com.yandex.div.model.BoolValue
import com.yandex.div.model.ColorValue
import com.yandex.div.model.DictValue
import com.yandex.div.model.DivTypedValue
import com.yandex.div.model.IntegerValue
import com.yandex.div.model.NumberValue
import com.yandex.div.model.StrValue
import com.yandex.div.model.UrlValue
import com.yandex.div.model.expression.Expression

public fun typedValue(value: String): DivTypedValue {
    return DivTypedValue.Str(StrValue(value = constant(value)))
}

public fun typedValue(value: Boolean): DivTypedValue {
    return DivTypedValue.Bool(BoolValue(value = constant(value)))
}

public fun typedValue(value: Long): DivTypedValue {
    return DivTypedValue.Integer(IntegerValue(value = constant(value)))
}

public fun typedValue(value: Expression<Long>): DivTypedValue {
    return DivTypedValue.Integer(IntegerValue(value = value))
}

public fun typedValue(value: Double): DivTypedValue {
    return DivTypedValue.Number(NumberValue(value = constant(value)))
}

public fun typedValue(value: JsonArray): DivTypedValue {
    return DivTypedValue.Array(ArrayValue(value = constant(value)))
}

public fun typedValue(value: JsonObject): DivTypedValue {
    return DivTypedValue.Dict(DictValue(value = constant(value)))
}

public fun typedColorValue(value: Long): DivTypedValue {
    return DivTypedValue.Color(ColorValue(value = constant(color(value))))
}

public fun typedUriValue(value: String): DivTypedValue {
    return DivTypedValue.Url(UrlValue(value = constant(Url.createUnchecked(value))))
}
