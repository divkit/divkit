package com.yandex.div.compose.views.slider

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer

internal fun interface SliderTextPainter {
    fun draw(scope: DrawScope, text: String, centerX: Float)
}

/**
 * Draws thumb text as a single line centered at `centerX` and at the middle of the draw area,
 * shifted by `offset`.
 */
@Composable
internal fun rememberSliderTextPainter(style: TextStyle, offset: Offset): SliderTextPainter {
    val measurer = rememberTextMeasurer()
    return remember(style, offset, measurer) {
        SliderTextPainter { scope, text, centerX ->
            val layout = measurer.measure(text, style, softWrap = false, maxLines = 1)
            scope.drawText(
                textLayoutResult = layout,
                topLeft = Offset(
                    x = centerX - layout.size.width / 2f + offset.x,
                    y = (scope.size.height - layout.size.height) / 2f + offset.y,
                ),
            )
        }
    }
}
