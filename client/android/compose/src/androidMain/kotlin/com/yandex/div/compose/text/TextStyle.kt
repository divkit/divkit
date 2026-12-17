package com.yandex.div.compose.text

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedColorValue
import com.yandex.div.compose.expressions.observedFloatValue
import com.yandex.div.compose.expressions.observedIntValue
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.utils.isRtlLayout
import com.yandex.div.compose.utils.toTextUnit
import com.yandex.div.core.json.JsonObject
import com.yandex.div.model.DivAlignmentHorizontal
import com.yandex.div.model.DivFontWeight
import com.yandex.div.model.DivLineStyle
import com.yandex.div.model.DivSizeUnit
import com.yandex.div.model.expression.Expression
import com.yandex.div.core.type.Color as DivColor

@Composable
internal fun observeBaseTextStyle(
    fontSize: Int,
    textAlignmentHorizontal: DivAlignmentHorizontal,
    fontSizeUnit: DivSizeUnit,
    textColor: Expression<DivColor>,
    fontWeight: Expression<DivFontWeight>?,
    fontWeightValue: Expression<Long>?,
    fontFamily: Expression<String>?,
    letterSpacing: Expression<Double>,
    lineHeight: Int?,
    fontFeatureSettings: Expression<String>? = null,
    fontVariationSettings: Expression<JsonObject>? = null,
): TextStyle {
    val weight = fontWeight?.observedValue()
    val weightValue = fontWeightValue?.observedIntValue()
    val textSize = fontSize.toTextUnit(fontSizeUnit)
    val resolvedLineHeight = lineHeight?.toTextUnit(fontSizeUnit)
    val resolvedLetterSpacing = letterSpacing(letterSpacing.observedFloatValue(), fontSize)
    val fontParams = FontParams(
        family = fontFamily?.observedValue(),
        weight = weight,
        weightValue = weightValue,
        variationSettings = fontVariationSettings?.observedValue(),
    )
    return TextStyle(
        color = textColor.observedColorValue(),
        fontSize = textSize,
        fontFamily = rememberFontFamily(fontParams),
        fontWeight = fontParams.weight,
        letterSpacing = resolvedLetterSpacing,
        textAlign = textAlignmentHorizontal.toTextAlign(isRtlLayout),
        textDirection = TextDirection.Content,
        lineHeight = resolvedLineHeight ?: TextUnit.Unspecified,
        lineHeightStyle = lineHeightStyle(resolvedLineHeight, textSize),
        fontFeatureSettings = fontFeatureSettings?.observedValue()?.takeIf { it.isNotBlank() },
    )
}

private fun lineHeightStyle(lineHeight: TextUnit?, fontSize: TextUnit): LineHeightStyle? {
    if (lineHeight == null) return null

    val trim = if (lineHeight < fontSize) {
        LineHeightStyle.Trim.Both
    } else {
        LineHeightStyle.Trim.None
    }

    return LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = trim,
        mode = LineHeightStyle.Mode.Tight,
    )
}

private fun DivAlignmentHorizontal.toTextAlign(
    isRtlLayout: Boolean
): TextAlign {
    return when (this) {
        DivAlignmentHorizontal.LEFT -> TextAlign.Left
        DivAlignmentHorizontal.RIGHT -> TextAlign.Right
        DivAlignmentHorizontal.CENTER -> TextAlign.Center
        DivAlignmentHorizontal.START ->
            if (isRtlLayout) TextAlign.Right else TextAlign.Left

        DivAlignmentHorizontal.END ->
            if (isRtlLayout) TextAlign.Left else TextAlign.Right
    }
}

internal fun letterSpacing(letterSpacing: Float, fontSize: Int): TextUnit {
    return if (letterSpacing != 0f) {
        (letterSpacing / fontSize).em
    } else {
        TextUnit.Unspecified
    }
}

@Composable
internal fun observedTextDecoration(
    strike: Expression<DivLineStyle>?,
    underline: Expression<DivLineStyle>?,
    component: DivLocalComponent = LocalComponent.current,
): TextDecoration? {
    val hasStrike = strike?.observedValue(component) == DivLineStyle.SINGLE
    val hasUnderline = underline?.observedValue(component) == DivLineStyle.SINGLE
    return when {
        hasStrike && hasUnderline -> TextDecoration.combine(
            listOf(TextDecoration.LineThrough, TextDecoration.Underline)
        )

        hasStrike -> TextDecoration.LineThrough
        hasUnderline -> TextDecoration.Underline
        strike != null || underline != null -> TextDecoration.None
        else -> null
    }
}
