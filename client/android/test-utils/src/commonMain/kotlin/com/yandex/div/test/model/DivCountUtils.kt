package com.yandex.div.test.model

import com.yandex.div.model.DivCount
import com.yandex.div.model.DivFixedCount
import com.yandex.div.model.DivInfinityCount

public fun fixedCount(value: Long): DivCount = DivCount.Fixed(DivFixedCount(constant(value)))

public fun infinityCount(): DivCount = DivCount.Infinity(DivInfinityCount())
