package com.yandex.div.test.data

import com.yandex.div2.DivTypedValue
import com.yandex.div2.IntegerValue
import com.yandex.div2.NumberValue
import com.yandex.div2.StrValue

public fun typedValue(value: String): DivTypedValue {
    return DivTypedValue.Str(StrValue(value = constant(value)))
}

public fun typedValue(value: Long): DivTypedValue {
    return DivTypedValue.Integer(IntegerValue(value = constant(value)))
}

public fun typedValue(value: Double): DivTypedValue {
    return DivTypedValue.Number(NumberValue(value = constant(value)))
}
