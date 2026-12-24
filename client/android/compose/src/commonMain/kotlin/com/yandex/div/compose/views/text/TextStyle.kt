package com.yandex.div.compose.views.text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import com.yandex.div.compose.expressions.observedColorValue
import com.yandex.div.compose.expressions.observedIntValue
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.text.observeBaseTextStyle
import com.yandex.div.compose.text.observedTextDecoration
import com.yandex.div.compose.utils.observeShadow
import com.yandex.div.model.DivAlignmentHorizontal
import com.yandex.div.model.DivSizeUnit
import com.yandex.div.model.DivText

@Immutable
internal data class ObservedTextMetrics(
    val fontSizeUnit: DivSizeUnit,
    val lineHeight: Int?,
)

@Composable
internal fun DivText.observeTextMetrics(): ObservedTextMetrics {
    return ObservedTextMetrics(
        fontSizeUnit = fontSizeUnit.observedValue(),
        lineHeight = lineHeight?.observedIntValue()?.takeIf { it > 0 },
    )
}

@Composable
internal fun DivText.observeTextStyle(
    fontSize: Int,
    textAlignmentHorizontal: DivAlignmentHorizontal,
    hyphens: Hyphens,
    metrics: ObservedTextMetrics,
): TextStyle {
    val baseStyle = observeBaseTextStyle(
        fontSize = fontSize,
        textAlignmentHorizontal = textAlignmentHorizontal,
        fontSizeUnit = metrics.fontSizeUnit,
        textColor = textColor,
        fontWeight = fontWeight,
        fontWeightValue = fontWeightValue,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        lineHeight = metrics.lineHeight,
        fontFeatureSettings = fontFeatureSettings,
        fontVariationSettings = fontVariationSettings,
    )
    return rememberExactLineHeight(baseStyle).copy(
        hyphens = hyphens,
        shadow = textShadow?.observeShadow(baseStyle.color.alpha),
        textDecoration = observedTextDecoration(strike, underline)
    )
}

@Composable
private fun rememberExactLineHeight(textStyle: TextStyle): TextStyle {
    val lineMetrics = getLineMetrics(
        textStyle = textStyle,
        isRequired = textStyle.lineHeight.isSpecified,
    ) ?: return textStyle
    val density = LocalDensity.current
    return remember(textStyle, lineMetrics, density) {
        val lineHeightPx = with(density) { textStyle.lineHeight.toPx() }
        val fontSizePx = with(density) { textStyle.fontSize.toPx() }
        val lineHeight = if (density.fontScale > 1f && fontSizePx > 0) {
            // Compose's nonlinear SP scaling preserves the line-height/font-size ratio.
            // At scale 2 and density 1, 20sp/30sp becomes 34px/51px instead of 34px/38px.
            // EM preserves the independently converted line height.
            exactLineHeight(lineHeightPx, fontSizePx)
        } else {
            textStyle.lineHeight
        }
        textStyle.copy(
            lineHeight = lineHeight,
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = if (lineHeightPx < lineMetrics.heightPx) {
                    LineHeightStyle.Trim.Both
                } else {
                    LineHeightStyle.Trim.None
                },
                mode = LineHeightStyle.Mode.Tight,
            ),
        )
    }
}

@Composable
internal fun DivText.observeFocusedTextStyle(
    textStyle: TextStyle,
    focusState: State<Boolean>?,
): TextStyle {
    val focusedColor = focusedTextColor ?: return textStyle
    if (focusState?.value != true) return textStyle
    return textStyle.copy(color = focusedColor.observedColorValue())
}

internal fun exactLineHeight(lineHeightPx: Float, fontSizePx: Float): TextUnit {
    val multiplier = lineHeightPx / fontSizePx
    // Prevent rounding from adding a pixel when Compose applies ceil(lineHeight).
    return if (multiplier * fontSizePx > lineHeightPx) {
        // For a positive multiplier, the preceding bit pattern is the next smaller Float.
        Float.fromBits(multiplier.toBits() - 1).em
    } else {
        multiplier.em
    }
}
