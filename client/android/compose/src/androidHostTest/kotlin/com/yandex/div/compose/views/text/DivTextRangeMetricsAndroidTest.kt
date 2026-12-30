package com.yandex.div.compose.views.text

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.yandex.div.model.DivTextAlignmentVertical
import com.yandex.div.model.DivTextAlignmentVertical.BASELINE
import com.yandex.div.model.DivTextAlignmentVertical.BOTTOM
import com.yandex.div.model.DivTextAlignmentVertical.TOP
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.doubleExpression
import com.yandex.div.test.model.text
import com.yandex.div.test.model.textImage
import com.yandex.div.test.model.textRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivTextRangeMetricsAndroidTest : DivTextLayoutTestBase() {

    @Test
    fun `range baseline offset raises a line without line height`() = runComposeUiTest {
        val baselineOffset = Variable.DoubleVariable("baseline_offset", 0.0)
        variableController.declare(baselineOffset)
        setContent(textWithRanges(textRange(baselineOffset = doubleExpression("@{baseline_offset}"))))
        val height = onNodeWithTag("text").getUnclippedBoundsInRoot().height

        baselineOffset.set(8.0)

        onNodeWithTag("text").assertHeightIsEqualTo(height + 8.dp)
    }

    @Test
    fun `range baseline offset disables vertical alignment`() = runComposeUiTest {
        val aligned = textRange(fontSize = 6, alignmentVertical = constant(DivTextAlignmentVertical.TOP))
        setContent(
            container(
                items = listOf(
                    textWithRanges(aligned, id = "aligned"),
                    textWithRanges(aligned, textRange(baselineOffset = constant(4.0)), id = "shifted"),
                )
            )
        )
        val height = onNodeWithTag("aligned").getUnclippedBoundsInRoot().height

        onNodeWithTag("shifted").assertHeightIsEqualTo(height + 4.dp)
    }

    @Test
    fun `last visible line takes the rest of a truncated text`() = runComposeUiTest {
        val text = "Text with several words that wrap onto more than two lines"
        setContent(
            textWithRanges(
                textRange(end = 4, fontSize = 16),
                textRange(start = 34, end = 38, fontSize = 16),
                text = text,
                lineHeight = 20,
                maxLines = 2,
                width = 100,
            )
        )

        assertEquals(text.length, rangeTextLayout().getLineEnd(1))
    }

    @Test
    fun `range top offset is not repeated on hyphenated lines`() = runComposeUiTest {
        val text = "Rent\u00ADgeno\u00ADelectro\u00ADcardio\u00ADgraphic"
        setContent(
            container(
                items = listOf(
                    textWithRanges(text = text, id = "plain", width = 60),
                    textWithRanges(textRange(end = 4, topOffset = constant(10)), text = text, id = "offset", width = 60),
                )
            )
        )
        val height = onNodeWithTag("plain").getUnclippedBoundsInRoot().height

        onNodeWithTag("offset").assertHeightIsEqualTo(height + 10.dp)
        assertTrue(VISIBLE_HYPHEN in renderedRangeText("offset").text)
    }

    @Test
    fun `images taller than the text line height align within the box of their line`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("Line\nText"),
                    lineHeight = 16,
                    images = listOf(
                        textImage(url = RANGE_IMAGE_URL, start = 6, height = 24, alignmentVertical = TOP, description = "top"),
                        textImage(url = RANGE_IMAGE_URL, start = 7, height = 24, alignmentVertical = BASELINE, description = "baseline"),
                        textImage(url = RANGE_IMAGE_URL, start = 8, height = 24, alignmentVertical = BOTTOM, description = "bottom"),
                    ),
                    ranges = listOf(textRange(start = 5, lineHeight = constant(40), topOffset = constant(10))),
                )
            )
            val top = onNodeWithTag("text").getUnclippedBoundsInRoot().top
            val layout = rangeTextLayout()

            assertPosition(top, layout.getLineTop(1), imageBounds("top").top)
            assertPosition(top, layout.getLineBaseline(1), imageBounds("baseline").bottom)
            assertPosition(top, layout.getLineBottom(1), imageBounds("bottom").bottom)
        }

    @Test
    fun `zero font size text keeps range line height`() = runComposeUiTest {
        setContent(
            text(
                fontSize = 0,
                id = "text",
                lineHeight = 20,
                ranges = listOf(textRange(end = 5, lineHeight = constant(30))),
                text = constant("First\nSecond"),
            )
        )

        onNodeWithTag("text").assertHeightIsEqualTo(50.dp)
    }

    @Test
    fun `zero font size text keeps line height with a taller inline image`() = runComposeUiTest {
        setContent(
            text(
                fontSize = 0,
                id = "text",
                images = listOf(textImage(url = RANGE_IMAGE_URL, start = 2, height = 32)),
                lineHeight = 20,
                text = constant("Text"),
            )
        )

        onNodeWithTag("text").assertHeightIsEqualTo(20.dp)
    }

    private fun ComposeUiTest.imageBounds(description: String) =
        onNodeWithContentDescription(description).getUnclippedBoundsInRoot()

    private fun ComposeUiTest.assertPosition(textTop: Dp, linePx: Float, actual: Dp) {
        val expected = textTop + with(density) { linePx.toDp() }
        assertEquals(expected.value, actual.value, absoluteTolerance = 0.5f)
    }
}
