package com.yandex.div.test.model

import com.yandex.div.model.DivAspect
import com.yandex.div.model.DivFixedSize
import com.yandex.div.model.DivMatchParentSize
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivSizeUnitValue
import com.yandex.div.model.DivWrapContentSize
import com.yandex.div.model.expression.Expression

public fun fixed(value: Int): DivSize = fixed(constant(value.toLong()))

public fun fixed(value: Expression<Long>): DivSize = DivSize.Fixed(DivFixedSize(value = value))

public fun matchParent(
    weight: Expression<Double>? = null,
    minSize: Int? = null,
    maxSize: Int? = null,
): DivSize = DivSize.MatchParent(DivMatchParentSize(
    weight = weight,
    minSize = minSize?.let { DivSizeUnitValue(value = constant(it.toLong())) },
    maxSize = maxSize?.let { DivSizeUnitValue(value = constant(it.toLong())) },
))

public fun matchParent(minSize: Expression<Long>): DivSize = DivSize.MatchParent(
    DivMatchParentSize(minSize = DivSizeUnitValue(value = minSize))
)

public fun wrapContent(
    constrained: Boolean = false,
    minSize: Int? = null,
    maxSize: Int? = null,
): DivSize = DivSize.WrapContent(DivWrapContentSize(
    constrained = if (constrained) constant(true) else null,
    minSize = minSize?.let { DivSizeUnitValue(value = constant(it.toLong())) },
    maxSize = maxSize?.let { DivSizeUnitValue(value = constant(it.toLong())) },
))

public fun aspect(ratio: Double): DivAspect = aspect(constant(ratio))

public fun aspect(ratio: Expression<Double>): DivAspect = DivAspect(ratio = ratio)
