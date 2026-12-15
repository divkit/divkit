package com.yandex.div.test.model

import com.yandex.div.core.type.Color
import com.yandex.div.model.DivAnimatedTextGradient
import com.yandex.div.model.DivLinearGradient
import com.yandex.div.model.DivStaticTextGradient
import com.yandex.div.model.DivTextGradient
import com.yandex.div.model.expression.ConstantExpressionList
import com.yandex.div.model.expression.Expression

public fun animatedTextGradient(
    duration: Expression<Long> = constant(1600L),
    colors: List<Color> = listOf(Color.rgb(255, 0, 0), Color.rgb(0, 0, 255)),
): DivTextGradient.Animated = DivTextGradient.Animated(
    DivAnimatedTextGradient(
        duration = duration,
        gradient = DivStaticTextGradient.Linear(
            DivLinearGradient(colors = ConstantExpressionList(colors)),
        ),
    ),
)
