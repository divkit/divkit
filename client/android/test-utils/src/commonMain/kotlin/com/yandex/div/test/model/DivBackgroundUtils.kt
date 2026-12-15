package com.yandex.div.test.model

import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.model.DivAbsoluteEdgeInsets
import com.yandex.div.model.DivBackground
import com.yandex.div.model.DivFilter
import com.yandex.div.model.DivImageBackground
import com.yandex.div.model.DivLinearGradient
import com.yandex.div.model.DivNinePatchBackground
import com.yandex.div.model.DivRadialGradient
import com.yandex.div.model.DivSolidBackground
import com.yandex.div.model.expression.ConstantExpressionList
import com.yandex.div.model.expression.Expression

public fun imageBackground(
    imageUrl: String,
    filters: List<DivFilter>? = null,
    preloadRequired: Boolean = false
): DivBackground.Image {
    return DivBackground.Image(
        value = DivImageBackground(
            filters = filters,
            imageUrl = constant(Url.createUnchecked(imageUrl)),
            preloadRequired = constant(preloadRequired)
        )
    )
}

public fun ninePatchBackground(
    imageUrl: String,
    insets: DivAbsoluteEdgeInsets = DivAbsoluteEdgeInsets()
): DivBackground.NinePatch = ninePatchBackground(constant(Url.createUnchecked(imageUrl)), insets)

public fun ninePatchBackground(
    imageUrl: Expression<Url>,
    insets: DivAbsoluteEdgeInsets = DivAbsoluteEdgeInsets()
): DivBackground.NinePatch {
    return DivBackground.NinePatch(
        value = DivNinePatchBackground(
            imageUrl = imageUrl,
            insets = insets
        )
    )
}

public fun linearGradientBackground(colors: List<Color>): DivBackground {
    return DivBackground.LinearGradient(
        value = DivLinearGradient(
            colors = ConstantExpressionList(colors)
        )
    )
}

public fun radialGradientBackground(colors: List<Color>): DivBackground {
    return DivBackground.RadialGradient(
        value = DivRadialGradient(
            colors = ConstantExpressionList(colors)
        )
    )
}

public fun solidBackground(color: Color): DivBackground = solidBackground(constant(color))

public fun solidBackground(color: Expression<Color>): DivBackground {
    return DivBackground.Solid(
        value = DivSolidBackground(color = color)
    )
}
