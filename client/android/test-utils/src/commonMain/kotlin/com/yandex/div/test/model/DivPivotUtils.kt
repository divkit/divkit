package com.yandex.div.test.model

import com.yandex.div.model.DivPivot
import com.yandex.div.model.DivPivotFixed

public fun fixedPivot(value: Int): DivPivot {
    return DivPivot.Fixed(DivPivotFixed(value = constant(value.toLong())))
}
