package com.yandex.div.compose.font

import androidx.compose.ui.text.font.FontFamily
import com.yandex.div.compose.di.DivContextScope

@DivContextScope
internal expect class LineMetricsMeasurer {
    fun measure(resolver: FontFamily.Resolver, params: FontMetricsParams): FontMetrics
}
