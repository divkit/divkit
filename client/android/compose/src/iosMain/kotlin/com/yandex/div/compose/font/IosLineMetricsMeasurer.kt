package com.yandex.div.compose.font

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.FontLoadResult
import com.yandex.div.compose.di.DivContextScope
import dev.zacsweers.metro.Inject
import org.jetbrains.skia.Font
import org.jetbrains.skia.impl.use
import kotlin.math.roundToInt

/**
 * Reads line metrics from the Skia font that Compose uses to lay out text with the same style.
 *
 * The integer metrics describe the line that Skia lays out for this font, as the Android ones
 * describe the line of `StaticLayout`: the height includes the leading and is rounded as a
 * whole, and the baseline is a descent above the bottom of the line.
 */
@DivContextScope
@Inject
internal class IosLineMetricsMeasurer : LineMetricsMeasurer {

    override fun measure(resolver: FontFamily.Resolver, params: FontMetricsParams): FontMetrics {
        val resolved = resolver.resolve(
            fontFamily = params.fontFamily,
            fontWeight = params.fontWeight,
            fontStyle = params.fontStyle,
            fontSynthesis = params.fontSynthesis,
        ).value as? FontLoadResult
        val metrics = Font(resolved?.typeface, params.fontSizePx).use { it.metrics }
        val heightPx = (metrics.descent.toDouble() - metrics.ascent + metrics.leading).roundToInt()
        val descentPx = metrics.descent.roundToInt()
        return FontMetrics(
            ascentPx = heightPx - descentPx,
            descentPx = descentPx,
            fontAscentPx = -metrics.ascent,
        )
    }
}
