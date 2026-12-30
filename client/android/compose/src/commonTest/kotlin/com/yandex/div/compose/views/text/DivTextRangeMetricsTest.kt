package com.yandex.div.compose.views.text

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.yandex.div.model.Div
import com.yandex.div.model.DivText
import com.yandex.div.model.DivTextAlignmentVertical
import com.yandex.div.model.DivTextAlignmentVertical.TOP
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.value.ExpressionValueConversion
import com.yandex.div.model.value.TypeHelper
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.text
import com.yandex.div.test.model.textImage
import com.yandex.div.test.model.textRange
import com.yandex.div.test.model.throwingErrorHandler
import com.yandex.div.test.model.wrapContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivTextRangeMetricsTest : DivTextLayoutTestBase() {

    @Test
    fun `range line height follows its expression`() = runComposeUiTest {
        val lineHeight = Variable.IntegerVariable("line_height", 20)
        variableController.declare(lineHeight)
        setContent(textWithRanges(textRange(lineHeight = intExpression("@{line_height}"))))

        lineHeight.set(40)

        onNodeWithTag("text").assertHeightIsEqualTo(40.dp)
    }

    @Test
    fun `range top offset follows its expression`() = runComposeUiTest {
        val topOffset = Variable.IntegerVariable("top_offset", 0)
        variableController.declare(topOffset)
        setContent(
            textWithRanges(textRange(lineHeight = constant(20), topOffset = intExpression("@{top_offset}")))
        )

        topOffset.set(10)

        onNodeWithTag("text").assertHeightIsEqualTo(30.dp)
    }

    @Test
    fun `range alignment follows its expression`() = runComposeUiTest {
        val alignment = Variable.StringVariable("alignment", "baseline")
        variableController.declare(alignment)
        setContent(
            textWithRanges(
                textRange(fontSize = 8, alignmentVertical = alignmentExpression("@{alignment}")),
                lineHeight = 30,
            )
        )
        assertTrue(renderedRangeText().spanStyles.none { it.item.baselineShift != null })

        alignment.set("top")

        assertTrue(renderedRangeText().spanStyles.any { it.item.baselineShift != null })
    }

    @Test
    fun `later range overrides line height where ranges overlap`() = runComposeUiTest {
        setContent(
            textWithRanges(textRange(lineHeight = constant(40)), textRange(lineHeight = constant(20)))
        )

        onNodeWithTag("text").assertHeightIsEqualTo(20.dp)
    }

    @Test
    fun `range top offset applies only to the line where the range starts`() = runComposeUiTest {
        setContent(
            textWithRanges(
                textRange(lineHeight = constant(20), topOffset = constant(10)),
                textRange(start = 6, lineHeight = constant(20)),
                text = "First\nSecond",
            )
        )

        onNodeWithTag("text").assertHeightIsEqualTo(50.dp)
    }

    @Test
    fun `range line height on the visible end of a start truncated line sets its height`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("Text with several words that wrap onto more than two lines"),
                    maxLines = 1,
                    truncate = DivText.Truncate.START,
                    width = fixed(100),
                    ranges = listOf(textRange(start = 53, lineHeight = constant(60))),
                )
            )

            onNodeWithTag("text").assertHeightIsEqualTo(60.dp)
        }

    @Test
    fun `range line height on the visible end of a middle truncated line sets its height`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("Text with several words that wrap onto more than two lines"),
                    maxLines = 1,
                    truncate = DivText.Truncate.MIDDLE,
                    width = fixed(100),
                    ranges = listOf(textRange(start = 53, lineHeight = constant(60))),
                )
            )

            onNodeWithTag("text").assertHeightIsEqualTo(60.dp)
        }

    @Test
    fun `ranges on lines hidden by max lines do not change the last visible line`() =
        runComposeUiTest {
            val text = "First\nSecond\nThird"
            setContent(
                container(
                    items = listOf(
                        textWithRanges(textRange(end = 5, lineHeight = constant(20)), text = text, id = "plain", maxLines = 2),
                        textWithRanges(
                            textRange(end = 5, lineHeight = constant(20)),
                            textRange(start = 13, lineHeight = constant(60), topOffset = constant(30)),
                            text = text,
                            id = "hidden",
                            maxLines = 2,
                        ),
                    )
                )
            )
            val height = onNodeWithTag("plain").getUnclippedBoundsInRoot().height

            onNodeWithTag("hidden").assertHeightIsEqualTo(height)
        }

    @Test
    fun `empty line after a trailing line feed keeps the text line height without the top offset`() =
        runComposeUiTest {
            val range = textRange(end = 4, topOffset = constant(10))
            setContent(
                container(
                    items = listOf(
                        textWithRanges(range, text = "Text\n", id = "limited", lineHeight = 30, maxLines = 2),
                        textWithRanges(range, text = "Text\n", id = "unlimited", lineHeight = 30),
                    )
                )
            )

            onNodeWithTag("limited").assertHeightIsEqualTo(70.dp)
            onNodeWithTag("unlimited").assertHeightIsEqualTo(70.dp)
        }

    @Test
    fun `trailing spaces before a line feed hang like in plain text`() = runComposeUiTest {
        setContent(
            textWithRanges(
                textRange(end = 1, fontSize = 12),
                text = "a" + " ".repeat(40) + "\nb",
                lineHeight = 16,
                width = 100,
            )
        )

        onNodeWithTag("text").assertHeightIsEqualTo(32.dp)
    }

    @Test
    fun `lines split at a line feed keep the wrap content width of plain text`() =
        runComposeUiTest {
            val text = "Widest line  \nSecond"
            setContent(
                container(
                    items = listOf(
                        text(id = "plain", text = constant(text), width = wrapContent()),
                        text(
                            id = "split",
                            text = constant(text),
                            width = wrapContent(),
                            ranges = listOf(textRange(end = 1, lineHeight = constant(30))),
                        ),
                    )
                )
            )
            val width = onNodeWithTag("plain").getUnclippedBoundsInRoot().width

            onNodeWithTag("split").assertWidthIsEqualTo(width)
        }

    @Test
    fun `lines with images or font ranges keep the text line height before a line feed`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("First\nSecond"),
                    lineHeight = 16,
                    images = listOf(
                        textImage(url = RANGE_IMAGE_URL, start = 2, height = 24),
                        textImage(url = RANGE_IMAGE_URL, start = 8, height = 10, alignmentVertical = TOP),
                    ),
                    ranges = listOf(textRange(end = 1, fontSize = 12)),
                )
            )
            val layout = rangeTextLayout()

            onNodeWithTag("text").assertHeightIsEqualTo(32.dp)
            assertEquals(layout.getLineBaseline(0) - layout.getLineTop(0), layout.getLineBaseline(1) - layout.getLineTop(1))
        }

    @Test
    fun `last visible line with an image keeps the text line height under max lines`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("First\nSecond"),
                    lineHeight = 16,
                    maxLines = 1,
                    images = listOf(textImage(url = RANGE_IMAGE_URL, start = 2, height = 24)),
                )
            )

            onNodeWithTag("text").assertHeightIsEqualTo(16.dp)
        }

    @Test
    fun `text split at a line feed keeps the line feed for accessibility`() = runComposeUiTest {
        setContent(textWithRanges(textRange(end = 5, lineHeight = constant(40)), text = "First\nSecond"))

        onNodeWithTag("text").assertContentDescriptionEquals("First\nSecond")
    }

    @Test
    fun `zero font size text keeps line height with a range font size`() = runComposeUiTest {
        setContent(
            text(
                fontSize = 0,
                id = "text",
                lineHeight = 20,
                ranges = listOf(textRange(fontSize = 12)),
                text = constant("First\nSecond"),
            )
        )

        onNodeWithTag("text").assertHeightIsEqualTo(40.dp)
    }

    private fun alignmentExpression(expression: String): Expression<DivTextAlignmentVertical> {
        return MutableExpression(
            expressionKey = "test",
            rawExpression = expression,
            converter = DivTextAlignmentVertical::fromString,
            validator = { true },
            valueConversion = ExpressionValueConversion.DEFAULT,
            evaluationErrorHandler = throwingErrorHandler,
            typeHelper = TypeHelper.from(default = DivTextAlignmentVertical.BASELINE) {
                it is DivTextAlignmentVertical
            },
        )
    }
}

internal const val RANGE_IMAGE_URL = "https://image"

internal fun textWithRanges(
    vararg ranges: DivText.Range,
    text: String = "Text",
    id: String = "text",
    lineHeight: Long? = null,
    maxLines: Long? = null,
    width: Int? = null,
): Div {
    return text(
        id = id,
        text = constant(text),
        ranges = ranges.toList(),
        lineHeight = lineHeight,
        maxLines = maxLines,
        width = width?.let { fixed(it) } ?: matchParent(),
    )
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.renderedRangeText(tag: String = "text") = onNodeWithTag(tag)
    .fetchSemanticsNode().config[SemanticsProperties.Text].single()

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.rangeTextLayout(): TextLayoutResult {
    val results = mutableListOf<TextLayoutResult>()
    onNode(
        hasAnyAncestor(hasTestTag("text")) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
        useUnmergedTree = true,
    ).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
    return results.single()
}
