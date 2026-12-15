package com.yandex.div.histogram

import com.yandex.div.core.histogram.HistogramFilter as CoreHistogramFilter
/**
 * Filter for reporting histogram.
 */
@Deprecated("Use com.yandex.div.core.histogram.HistogramFilter instead.")
fun interface HistogramFilter : CoreHistogramFilter {

    companion object {
        val ON: HistogramFilter = HistogramFilter { true }
        val OFF: HistogramFilter = HistogramFilter { false }
    }
}
