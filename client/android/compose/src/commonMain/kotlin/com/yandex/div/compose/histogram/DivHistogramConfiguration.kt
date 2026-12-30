package com.yandex.div.compose.histogram

import com.yandex.div.core.histogram.HistogramBridge

/**
 * Configuration for [com.yandex.div.compose.DivView] performance histograms reporting.
 */
public interface DivHistogramConfiguration {
    public val isEnabled: Boolean
    public val componentName: String
    public val histogramBridge: HistogramBridge
}
