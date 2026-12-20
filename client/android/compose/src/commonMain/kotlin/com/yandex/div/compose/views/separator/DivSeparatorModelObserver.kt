package com.yandex.div.compose.views.separator

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.yandex.div.compose.expressions.observedColorValue
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.model.DivSeparator
import com.yandex.div.model.DivSeparator.DelimiterStyle.Orientation

@Composable
internal fun DivSeparator.observedModel(): DivSeparatorModel {
    val style = delimiterStyle
    val orientation = style?.orientation.observedValue(Orientation.HORIZONTAL)
    return DivSeparatorModel(
        color = style?.color?.observedColorValue() ?: DEFAULT_COLOR,
        isHorizontal = orientation == Orientation.HORIZONTAL
    )
}

private val DEFAULT_COLOR = Color(alpha = 0.078f, red = 0f, green = 0f, blue = 0f)
