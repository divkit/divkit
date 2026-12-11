package com.yandex.div.test.data

import androidx.core.net.toUri
import com.yandex.div.json.expressions.Expression
import com.yandex.div2.ArrayValue
import com.yandex.div2.BoolValue
import com.yandex.div2.ColorValue
import com.yandex.div2.DictValue
import com.yandex.div2.DivTypedValue
import com.yandex.div2.IntegerValue
import com.yandex.div2.NumberValue
import com.yandex.div2.StrValue
import com.yandex.div2.UrlValue
import org.json.JSONArray
import org.json.JSONObject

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

public fun typedValue(value: JSONArray): DivTypedValue {
    return DivTypedValue.Array(ArrayValue(value = constant(value)))
}

public fun typedValue(value: JSONObject): DivTypedValue {
    return DivTypedValue.Dict(DictValue(value = constant(value)))
}

public fun typedColorValue(value: Long): DivTypedValue {
    return DivTypedValue.Color(ColorValue(value = constant(value.toInt())))
}

public fun typedUriValue(value: String): DivTypedValue {
    return DivTypedValue.Url(UrlValue(value = constant(value.toUri())))
}
