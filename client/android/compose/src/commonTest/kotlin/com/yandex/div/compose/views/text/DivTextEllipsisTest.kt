package com.yandex.div.compose.views.text

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import com.yandex.div.core.json.JsonArray
import com.yandex.div.model.Div
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivFontWeight
import com.yandex.div.model.DivText
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.animatedTextGradient
import com.yandex.div.test.model.arrayExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.separator
import com.yandex.div.test.model.text
import com.yandex.div.test.model.textImage
import com.yandex.div.test.model.textRange
import com.yandex.div.test.model.uriExpression
import com.yandex.div.test.model.wrapContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Truncation is driven by real text measurement, which the legacy Robolectric graphics
// pipeline does not provide: without NATIVE the text always reports as fitting.
@OptIn(ExperimentalTestApi::class)
class DivTextEllipsisTest : DivTextLayoutTestBase() {

    @Test
    fun `custom ellipsis is appended to the truncated text`() = runComposeUiTest {
        setContent(
            text(
                id = "text",
                text = constant("A very long text that does not fit into a single line"),
                maxLines = 1,
                ellipsis = ellipsis(constant("… more")),
                width = fixed(100)
            )
        )

        onNodeWithTag("text")
            .assert(textStartsWith("A very"))
            .assert(textEndsWith("… more"))
    }

    @Test
    fun `custom ellipsis is not applied when the text fits`() = runComposeUiTest {
        setContent(
            text(
                id = "text",
                text = constant("Short"),
                maxLines = 1,
                ellipsis = ellipsis(constant("… more")),
                width = fixed(100)
            )
        )

        onNodeWithTag("text").assertTextEquals("Short")
    }

    @Test
    fun `custom ellipsis wider than line renders empty text`() = runComposeUiTest {
        setContent(
            text(
                id = "text",
                text = constant("Text"),
                maxLines = 1,
                ellipsis = ellipsis(constant("… more")),
                width = fixed(1)
            )
        )

        onNodeWithTag("text").assertTextEquals("")
    }

    @Test
    fun `custom ellipsis renders empty text when height allows zero visible lines`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("Text"),
                    maxLines = 1,
                    autoEllipsize = constant(true),
                    ellipsis = ellipsis(constant("… more")),
                    height = fixed(0),
                    width = fixed(100),
                )
            )

            onNodeWithTag("text").assertTextEquals("")
        }

    @Test
    fun `custom ellipsis does not split an inline image at the truncation boundary`() =
        runComposeUiTest {
            // Arrange
            val content = text(
                id = "text",
                text = constant("AAAAAA"),
                fontSize = 20,
                maxLines = 1,
                ellipsis = ellipsis(constant("...")),
                images = listOf(
                    textImage(
                        url = "https://divkit.tech/image.png",
                        start = 2,
                    )
                ),
                width = fixed(70),
            )

            // Act
            setContent(content)

            // Assert
            val rendered = onNodeWithTag("text")
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .single()
            val imageAnnotations = rendered.getStringAnnotations(0, rendered.length)
                .filter { annotation -> annotation.item == "inline-image-0" }
            assertTrue(rendered.text.startsWith("AA"))
            assertTrue(rendered.text.endsWith("..."))
            assertTrue(
                imageAnnotations.isEmpty() || imageAnnotations.single().let { annotation ->
                    annotation.end - annotation.start == 1 &&
                        rendered.text.substring(annotation.start, annotation.end) == "\u2060"
                }
            )
        }

    @Test
    fun `standard ellipsis keeps native rendering before emoji grapheme`() = runComposeUiTest {
        // Arrange
        val sourceText = "prefix 👨‍👩‍👧‍👦 suffix"

        // Act
        setContent(
            text(
                id = "text",
                text = constant(sourceText),
                fontSize = 20,
                maxLines = 1,
                width = fixed(75)
            )
        )

        // Assert
        onNodeWithTag("text").assertTextEquals(sourceText)
    }

    @Test
    fun `standard word ellipsis renders the configured suffix`() = runComposeUiTest {
        setContent(
            text(
                id = "text",
                text = constant("A long text that does not fit"),
                truncatePolicy = DivText.TruncatePolicy.WORD,
                maxLines = 1,
                width = fixed(100)
            )
        )

        onNodeWithTag("text")
            .assert(textEndsWith("…"))
    }

    @Test
    fun `word ellipsis exposes full source text to accessibility`() = runComposeUiTest {
        val sourceText = "A long text that does not fit"
        setContent(
            text(
                id = "text",
                text = constant(sourceText),
                truncatePolicy = DivText.TruncatePolicy.WORD,
                maxLines = 1,
                width = fixed(100),
            )
        )

        onNodeWithTag("text").assertContentDescriptionEquals(sourceText)
    }

    @Test
    fun `ellipsis is not applied without max_lines`() = runComposeUiTest {
        setContent(
            text(
                id = "text",
                text = constant("A very long text that does not fit into a single line"),
                ellipsis = ellipsis(constant("… more")),
                width = fixed(100)
            )
        )

        onNodeWithTag("text")
            .assertTextEquals("A very long text that does not fit into a single line")
    }

    @Test
    fun `ellipsis changes when its variable changes`() = runComposeUiTest {
        val variable = Variable.StringVariable("suffix", "… more")
        variableController.declare(variable)

        setContent(
            text(
                id = "text",
                text = constant("A very long text that does not fit into a single line"),
                maxLines = 1,
                ellipsis = ellipsis(expression("@{suffix}")),
                width = fixed(100)
            )
        )

        onNodeWithTag("text").assert(textEndsWith("… more"))

        variable.set("… ещё")

        onNodeWithTag("text").assert(textEndsWith("… ещё"))
    }

    @Test
    fun `standard ellipsis switches to custom rendering when its variable changes`() =
        runComposeUiTest {
            val variable = Variable.StringVariable("suffix", "…")
            variableController.declare(variable)
            setContent(text(
                id = "text",
                text = constant("A very long text that does not fit into a single line"),
                maxLines = 1,
                ellipsis = ellipsis(expression("@{suffix}")),
                width = fixed(100),
            ))
            waitForIdle()

            variable.set("… more")

            onNodeWithTag("text").assert(textEndsWith("… more"))
        }

    @Test
    fun `custom ellipsis switches to native rendering when its variable changes`() =
        runComposeUiTest {
            val variable = Variable.StringVariable("suffix", "… more")
            variableController.declare(variable)
            val sourceText = "A very long text that does not fit into a single line"
            setContent(text(
                id = "text",
                text = constant(sourceText),
                maxLines = 1,
                ellipsis = ellipsis(expression("@{suffix}")),
                width = fixed(100),
            ))
            waitForIdle()

            variable.set("…")

            onNodeWithTag("text").assertTextEquals(sourceText)
        }

    @Test
    fun `ellipsized text keeps the intrinsic width of the untruncated text`() = runComposeUiTest {
        setContent(
            container(
                items = listOf(
                    intrinsicWidthContainer(
                        id = "ellipsized",
                        text = text(
                            text = constant("short\nsecond line that is much longer"),
                            maxLines = 1,
                            ellipsis = ellipsis(constant("… more"))
                        )
                    ),
                    intrinsicWidthContainer(
                        id = "reference",
                        text = text(text = constant("short\nsecond line that is much longer"))
                    )
                )
            )
        )

        assertEquals(nodeWidth("reference"), nodeWidth("ellipsized"))
    }

    @Test
    fun `wrap_content text is ellipsized after the last visible line`() = runComposeUiTest {
        setContent(
            text(
                id = "text",
                text = constant("short\nsecond line that is much longer"),
                maxLines = 1,
                ellipsis = ellipsis(constant("… more")),
                width = wrapContent()
            )
        )

        onNodeWithTag("text").assertTextEquals("short… more")
    }

    @Test
    fun `custom ellipsis keeps text before hard line break`() = runComposeUiTest {
        setContent(
            text(
                id = "text",
                text = constant("first\nsecond\nthird"),
                fontSize = 20,
                maxLines = 2,
                ellipsis = ellipsis(constant("… more")),
                width = fixed(200),
            )
        )

        onNodeWithTag("text").assertTextEquals("first\nsecond… more")
    }

    @Test
    fun `custom ellipsis shares animated gradient brush`() = runComposeUiTest {
        // Arrange
        mainClock.autoAdvance = false
        val content = text(
            id = "text",
            text = constant("A very long text that does not fit into a single line"),
            maxLines = 1,
            ellipsis = ellipsis(constant("… more")),
            width = fixed(constant(100)),
            textGradient = animatedTextGradient(),
        )

        // Act
        setContent(content)

        // Assert
        val rendered = onNodeWithTag("text")
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .single()
        val gradientSpan = rendered.spanStyles.single { span -> span.item.brush != null }
        assertEquals(0, gradientSpan.start)
        assertEquals(rendered.length, gradientSpan.end)
    }

    @Test
    fun `custom ellipsis is not appended at the container height without auto_ellipsize`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("first\nsecond\nthird"),
                    fontSize = 20,
                    maxLines = 3,
                    ellipsis = ellipsis(constant("… more")),
                    height = fixed(30),
                )
            )

            onNodeWithTag("text").assertTextEquals("first\nsecond\nthird")
        }

    @Test
    fun `word ellipsis is not appended at the container height without auto_ellipsize`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("first\nsecond\nthird"),
                    fontSize = 20,
                    maxLines = 3,
                    truncatePolicy = DivText.TruncatePolicy.WORD,
                    height = fixed(30),
                )
            )

            onNodeWithTag("text").assertTextEquals("first\nsecond\nthird")
        }

    @Test
    fun `word ellipsis is appended at the container height with auto_ellipsize`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("alpha beta gamma delta"),
                    fontSize = 20,
                    autoEllipsize = constant(true),
                    truncatePolicy = DivText.TruncatePolicy.WORD,
                    width = fixed(150),
                    height = fixed(30),
                )
            )

            onNodeWithTag("text").assertTextEquals("alpha beta…")
        }

    @Test
    fun `custom ellipsis is not appended at the container height when truncate is none`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("first\nsecond\nthird"),
                    fontSize = 20,
                    autoEllipsize = constant(true),
                    truncate = DivText.Truncate.NONE,
                    ellipsis = ellipsis(constant("… more")),
                    height = fixed(30),
                )
            )

            onNodeWithTag("text").assertTextEquals("first\nsecond\nthird")
        }

    @Test
    fun `custom ellipsis is appended at the container height with auto_ellipsize`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("first\nsecond\nthird"),
                    fontSize = 20,
                    autoEllipsize = constant(true),
                    ellipsis = ellipsis(constant("… more")),
                    height = fixed(30),
                )
            )

            onNodeWithTag("text").assertTextEquals("first… more")
        }

    @Test
    fun `text is not cropped when it hides no more lines than min_hidden_lines`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("first\nsecond\nthird"),
                    maxLines = 1,
                    minHiddenLines = constant(2),
                )
            )

            assertEquals(3, ellipsisTextLayout().lineCount)
        }

    @Test
    fun `text is cropped when min_hidden_lines changes`() = runComposeUiTest {
        val variable = Variable.IntegerVariable("min_hidden_lines", 3)
        variableController.declare(variable)
        setContent(
            text(
                id = "text",
                text = constant("first\nsecond\nthird\nfourth"),
                maxLines = 1,
                minHiddenLines = intExpression("@{min_hidden_lines}"),
            )
        )
        assertEquals(4, ellipsisTextLayout().lineCount)

        variable.set(2)

        assertEquals(1, ellipsisTextLayout().lineCount)
    }

    @Test
    fun `text is not cropped when min_hidden_lines exceeds the integer range`() = runComposeUiTest {
        setContent(
            text(
                id = "text",
                text = constant("first\nsecond\nthird\nfourth"),
                maxLines = 1,
                minHiddenLines = constant(4294967298),
            )
        )

        assertEquals(4, ellipsisTextLayout().lineCount)
    }

    @Test
    fun `custom ellipsis is appended when min_hidden_lines crops the text`() = runComposeUiTest {
        setContent(
            text(
                id = "text",
                text = constant("first\nsecond\nthird\nfourth"),
                maxLines = 1,
                minHiddenLines = constant(2),
                ellipsis = ellipsis(constant("… more")),
            )
        )

        onNodeWithTag("text").assertTextEquals("first… more")
    }

    @Test
    fun `text cropped by min_hidden_lines fits a taller custom ellipsis`() = runComposeUiTest {
        setContent(
            text(
                id = "text",
                text = constant("first\nsecond\nthird\nfourth"),
                fontSize = 12,
                maxLines = 1,
                minHiddenLines = constant(2),
                ellipsis = DivText.Ellipsis(
                    text = constant("… more"),
                    ranges = listOf(textRange(fontSize = 48)),
                ),
            )
        )

        onNodeWithTag("text").assertTextEquals("first… more")
        val layout = ellipsisTextLayout()
        assertEquals(1, layout.lineCount)
        assertTrue(nodeHeight("text") >= layout.getLineBottom(0))
    }

    @Test
    fun `custom ellipsis is not appended when min_hidden_lines keeps all lines`() =
        runComposeUiTest {
            setContent(
                text(
                    id = "text",
                    text = constant("first\nsecond\nthird"),
                    maxLines = 1,
                    minHiddenLines = constant(2),
                    ellipsis = ellipsis(constant("… more")),
                )
            )

            onNodeWithTag("text").assertTextEquals("first\nsecond\nthird")
        }

    @Test
    fun `text cropped by min_hidden_lines has the intrinsic height of max_lines lines`() =
        runComposeUiTest {
            setContent(
                container(
                    items = listOf(
                        intrinsicHeightContainer(
                            id = "cropped",
                            text = text(
                                text = constant("first\nsecond\nthird\nfourth"),
                                maxLines = 1,
                                minHiddenLines = constant(2),
                            )
                        ),
                        intrinsicHeightContainer(
                            id = "reference",
                            text = text(text = constant("first"))
                        )
                    )
                )
            )

            assertEquals(nodeHeight("reference"), nodeHeight("cropped"))
        }

    @Test
    fun `ellipsis image is placed in the custom ellipsis`() = runComposeUiTest {
        setContent(
            longText(
                DivText.Ellipsis(
                    text = constant("… more"),
                    images = listOf(textImage(url = "https://divkit.tech/image.png", start = 1)),
                )
            )
        )

        onNodeWithTag("text").assert(textEndsWith("…\u2060\u2060 more"))
    }

    @Test
    fun `ellipsis image does not replace the text image with the same index`() = runComposeUiTest {
        setContent(
            longText(
                ellipsis = DivText.Ellipsis(
                    text = constant("… more"),
                    images = listOf(textImage(url = "https://divkit.tech/ellipsis.png", description = "Ellipsis")),
                ),
                images = listOf(textImage(url = "https://divkit.tech/text.png", description = "Text")),
            )
        )

        onNodeWithContentDescription("Text", useUnmergedTree = true).assertExists()
        onNodeWithContentDescription("Ellipsis", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `ellipsis image builder builds images from data`() = runComposeUiTest {
        setContent(
            longText(
                DivText.Ellipsis(
                    text = constant("… more"),
                    imageBuilder = imageBuilder(constant(jsonArray(jsonObject("pos" to 1)))),
                )
            )
        )

        onNodeWithTag("text").assert(textEndsWith("…\u2060\u2060 more"))
    }

    @Test
    fun `ellipsis image builder replaces static ellipsis images`() = runComposeUiTest {
        setContent(
            longText(
                DivText.Ellipsis(
                    text = constant("… more"),
                    imageBuilder = imageBuilder(constant(jsonArray(jsonObject("pos" to 1)))),
                    images = listOf(textImage(url = "https://divkit.tech/image.png", start = 6)),
                )
            )
        )

        onNodeWithTag("text").assert(textEndsWith("…\u2060\u2060 more"))
    }

    @Test
    fun `ellipsis images follow builder data`() = runComposeUiTest {
        val source = Variable.ArrayVariable("source", jsonArray(jsonObject("pos" to 1)))
        variableController.declare(source)
        setContent(
            longText(
                DivText.Ellipsis(
                    text = constant("… more"),
                    imageBuilder = imageBuilder(arrayExpression("@{source}")),
                )
            )
        )

        source.set(jsonArray(jsonObject("pos" to 6)))

        onNodeWithTag("text").assert(textEndsWith("… more\u2060\u2060"))
    }

    @Test
    fun `ellipsis range builder builds ranges from data`() = runComposeUiTest {
        setContent(
            longText(
                DivText.Ellipsis(
                    text = constant("… more"),
                    rangeBuilder = rangeBuilder(constant(jsonArray(jsonObject("start" to 2, "end" to 6)))),
                )
            )
        )

        assertEquals(listOf("more"), styledTexts())
    }

    @Test
    fun `ellipsis range builder replaces static ellipsis ranges`() = runComposeUiTest {
        setContent(
            longText(
                DivText.Ellipsis(
                    text = constant("… more"),
                    rangeBuilder = rangeBuilder(constant(jsonArray(jsonObject("start" to 2, "end" to 6)))),
                    ranges = listOf(textRange(start = 0, end = 1, fontSize = 20)),
                )
            )
        )

        assertEquals(listOf("more"), styledTexts())
    }

    @Test
    fun `ellipsis ranges follow builder data`() = runComposeUiTest {
        val source = Variable.ArrayVariable("source", jsonArray(jsonObject("start" to 2, "end" to 6)))
        variableController.declare(source)
        setContent(
            longText(
                DivText.Ellipsis(
                    text = constant("… more"),
                    rangeBuilder = rangeBuilder(arrayExpression("@{source}")),
                )
            )
        )

        source.set(jsonArray(jsonObject("start" to 2, "end" to 4)))

        assertEquals(listOf("mo"), styledTexts())
    }

    private fun ellipsis(text: Expression<String>) = DivText.Ellipsis(text = text)

    private fun longText(ellipsis: DivText.Ellipsis, images: List<DivText.Image>? = null) = text(
        id = "text",
        text = constant("A very long text that does not fit into a single line"),
        images = images,
        maxLines = 1,
        ellipsis = ellipsis,
        width = fixed(100),
    )

    private fun imageBuilder(data: Expression<JsonArray>) = DivText.ImageBuilder(
        data = data,
        prototypes = listOf(
            DivText.ImageBuilder.Prototype(
                image = DivText.Image(
                    start = intExpression("@{it.getInteger('pos')}"),
                    url = uriExpression("https://divkit.tech/image.png"),
                ),
            )
        ),
    )

    private fun rangeBuilder(data: Expression<JsonArray>) = DivText.RangeBuilder(
        data = data,
        prototypes = listOf(
            DivText.RangeBuilder.Prototype(
                range = DivText.Range(
                    end = intExpression("@{it.getInteger('end')}"),
                    fontWeight = constant(DivFontWeight.BOLD),
                    start = intExpression("@{it.getInteger('start')}"),
                ),
            )
        ),
    )

    private fun ComposeUiTest.styledTexts(): List<String> {
        waitForIdle()
        val text = onNodeWithTag("text").fetchSemanticsNode()
            .config[SemanticsProperties.Text].single()
        return text.spanStyles.map { text.text.substring(it.start, it.end) }
    }

    private fun intrinsicWidthContainer(id: String, text: Div) = container(
        id = id,
        width = wrapContent(),
        items = listOf(text(text = constant("S"), width = matchParent()), text)
    )

    private fun intrinsicHeightContainer(id: String, text: Div) = container(
        id = id,
        orientation = DivContainer.Orientation.HORIZONTAL,
        items = listOf(text, separator(height = matchParent()))
    )

    private fun ComposeUiTest.nodeWidth(id: String) =
        onNodeWithTag(id).fetchSemanticsNode().size.width

    private fun ComposeUiTest.nodeHeight(id: String) =
        onNodeWithTag(id).fetchSemanticsNode().size.height
}

private fun textStartsWith(prefix: String) = SemanticsMatcher("text starts with '$prefix'") {
    it.textValue.startsWith(prefix)
}

private fun textEndsWith(suffix: String) = SemanticsMatcher("text ends with '$suffix'") {
    it.textValue.endsWith(suffix)
}

private val SemanticsNode.textValue: String
    get() = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString("") { it.text }

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.ellipsisTextLayout(): TextLayoutResult {
    val layouts = mutableListOf<TextLayoutResult>()
    onNodeWithTag("text").performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
        it(layouts)
    }
    return layouts.single()
}
