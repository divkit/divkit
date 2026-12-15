package com.yandex.div.test.model

import com.yandex.div.model.DivBorder
import com.yandex.div.model.DivCornersRadius
import com.yandex.div.model.expression.Expression

public fun border(
    cornerRadius: Int? = null,
    cornersRadius: DivCornersRadius? = null,
): DivBorder = border(
    cornerRadius = cornerRadius?.let { constant(it.toLong()) },
    cornersRadius = cornersRadius,
)

public fun border(
    cornerRadius: Expression<Long>?,
    cornersRadius: DivCornersRadius? = null,
): DivBorder = DivBorder(
    cornerRadius = cornerRadius,
    cornersRadius = cornersRadius,
)
