package com.yandex.div.test.data

import android.net.Uri
import androidx.core.net.toUri
import com.yandex.div.core.type.Color
import com.yandex.div.json.expressions.ConstantExpressionList
import com.yandex.div.json.expressions.Expression
import com.yandex.div2.DivAbsoluteEdgeInsets
import com.yandex.div2.DivBackground
import com.yandex.div2.DivFilter
import com.yandex.div2.DivImageBackground
import com.yandex.div2.DivLinearGradient
import com.yandex.div2.DivNinePatchBackground
import com.yandex.div2.DivRadialGradient
import com.yandex.div2.DivSolidBackground

fun imageBackground(
    imageUrl: String,
    filters: List<DivFilter>? = null,
    preloadRequired: Boolean = false
): DivBackground.Image {
    return DivBackground.Image(
        value = DivImageBackground(
            filters = filters,
            imageUrl = constant(imageUrl.toUri()),
            preloadRequired = constant(preloadRequired)
        )
    )
}

fun ninePatchBackground(
    imageUrl: String,
    insets: DivAbsoluteEdgeInsets = DivAbsoluteEdgeInsets()
): DivBackground.NinePatch = ninePatchBackground(constant(imageUrl.toUri()), insets)

fun ninePatchBackground(
    imageUrl: Expression<Uri>,
    insets: DivAbsoluteEdgeInsets = DivAbsoluteEdgeInsets()
): DivBackground.NinePatch {
    return DivBackground.NinePatch(
        value = DivNinePatchBackground(
            imageUrl = imageUrl,
            insets = insets
        )
    )
}

fun linearGradientBackground(colors: List<Color>): DivBackground {
    return DivBackground.LinearGradient(
        value = DivLinearGradient(
            colors = ConstantExpressionList(colors.map { it.toArgb() })
        )
    )
}

fun radialGradientBackground(colors: List<Color>): DivBackground {
    return DivBackground.RadialGradient(
        value = DivRadialGradient(
            colors = ConstantExpressionList(colors.map { it.toArgb() })
        )
    )
}

fun solidBackground(color: Color): DivBackground = solidBackground(constant(color.toArgb()))

fun solidBackground(color: Expression<Int>): DivBackground {
    return DivBackground.Solid(
        value = DivSolidBackground(color = color)
    )
}
