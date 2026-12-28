package com.yandex.div.compose.font

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.TextUnit

@Immutable
internal data class LineMetrics(
    val ascent: TextUnit,
    val descent: TextUnit,
    val ascentPx: Int,
    val descentPx: Int,
    val fontAscentPx: Float,
) {
    val heightPx: Float get() = (ascentPx + descentPx).toFloat()
}
