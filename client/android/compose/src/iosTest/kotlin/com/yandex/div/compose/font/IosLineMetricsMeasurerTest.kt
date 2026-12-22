package com.yandex.div.compose.font

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.platform.Typeface
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.impl.use
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class IosLineMetricsMeasurerTest {

    private val fontFamilyResolver = createFontFamilyResolver()
    private val density = Density(density = 1f, fontScale = 1f)
    private val textMeasurer = TextMeasurer(fontFamilyResolver, density, LayoutDirection.Ltr)
    private val measurer = IosLineMetricsMeasurer()

    private fun measure(style: TextStyle) =
        measurer.measure(fontFamilyResolver, FontMetricsParams(style, density))

    private fun styles(families: List<FontFamily>, fontSizes: List<Int>): List<TextStyle> {
        return families.flatMap { family ->
            fontSizes.map { TextStyle(fontFamily = family, fontSize = it.sp) }
        }
    }

    private fun fontWithLeading(): FontFamily {
        val typeface = assertNotNull(
            FontMgr.default.matchFamilyStyle(FONT_WITH_LEADING, FontStyle.NORMAL)
        )
        val leading = Font(typeface, 10f).use { it.metrics.leading }
        assertTrue(leading > 0f, "$FONT_WITH_LEADING is expected to have a leading")
        return FontFamily(Typeface(typeface))
    }

    @Test
    fun `line box matches the line that Compose lays out for the same style`() {
        val families = listOf(FontFamily.Default, FontFamily.Cursive, fontWithLeading())
        for (style in styles(families, fontSizes = listOf(13, 15, 28))) {
            val case = "${style.fontFamily} ${style.fontSize}"
            val line = textMeasurer.measure("Ag", style)

            val metrics = measure(style)

            assertEquals(
                expected = line.size.height,
                actual = metrics.ascentPx + metrics.descentPx,
                message = "height of $case",
            )
            assertEquals(
                expected = line.firstBaseline,
                actual = metrics.ascentPx.toFloat(),
                absoluteTolerance = HALF_PX,
                message = "baseline of $case",
            )
        }
    }

    @Test
    fun `font ascent matches the baseline of a font without leading`() {
        val families = listOf(FontFamily.Default, FontFamily.Cursive)
        for (style in styles(families, fontSizes = listOf(13, 28))) {
            val line = textMeasurer.measure("Ag", style)

            val metrics = measure(style)

            assertEquals(
                expected = line.firstBaseline,
                actual = metrics.fontAscentPx,
                absoluteTolerance = HALF_PX,
                message = "${style.fontFamily} ${style.fontSize}",
            )
        }
    }

    @Test
    fun `metrics scale linearly with the font size`() {
        val small = measure(TextStyle(fontFamily = FontFamily.Default, fontSize = 13.sp))

        val large = measure(TextStyle(fontFamily = FontFamily.Default, fontSize = 26.sp))

        assertEquals(2 * small.fontAscentPx, large.fontAscentPx, absoluteTolerance = 0.01f)
        assertEquals(
            expected = 2f * small.ascentPx,
            actual = large.ascentPx.toFloat(),
            absoluteTolerance = 2 * HALF_PX,
        )
        assertEquals(
            expected = 2f * small.descentPx,
            actual = large.descentPx.toFloat(),
            absoluteTolerance = 2 * HALF_PX,
        )
    }
}

private const val FONT_WITH_LEADING = "Hiragino Sans"
private const val HALF_PX = 0.5f
