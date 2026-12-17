package com.yandex.div.compose.views.text

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsMatcher.Companion.keyIsDefined
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestImageLoaderConfiguration
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContent
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.type.Url
import com.yandex.div.model.Div
import com.yandex.div.model.DivFixedSize
import com.yandex.div.model.DivText
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.value.ExpressionValueConversion
import com.yandex.div.model.value.TypeHelper
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.animatedTextGradient
import com.yandex.div.test.model.arrayExpression
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.doubleExpression
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.text
import com.yandex.div.test.model.throwingErrorHandler
import com.yandex.div.test.model.uriExpression
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class DivTextInlineImagesTest {

    @get:Rule
    val rule = createComposeRule()

    private val variableController = DivVariableController()
    private val imageLoaderConfiguration = TestImageLoaderConfiguration()

    private val configuration = divConfiguration {
        imageLoaderConfiguration = this@DivTextInlineImagesTest.imageLoaderConfiguration
        reporter = TestReporter()
        variableController = this@DivTextInlineImagesTest.variableController
    }

    @Test
    fun `inline image keeps animated gradient on the surrounding text`() {
        // Arrange
        rule.mainClock.autoAdvance = false
        val content = text(
            id = "text",
            text = "abc",
            images = listOf(inlineImage(constant(1L))),
            textGradient = animatedTextGradient(),
        )

        // Act
        rule.setContent(configuration = configuration, data = data(content))

        // Assert
        val rendered = rule.onNodeWithTag("text")
            .fetchSemanticsNode().config[SemanticsProperties.Text].single()
        assertEquals("a\u2060\u2060bc", rendered.text)
        val gradientSpan = rendered.spanStyles.single { it.item.brush != null }
        assertEquals(0 until 5, gradientSpan.start until gradientSpan.end)
        assertNotNull(gradientSpan.item.brush)
    }

    @Test
    fun `image position changes when expression value changes`() {
        val position = Variable.IntegerVariable("image_position", 0)
        variableController.declare(position)
        rule.setContent(
            configuration = configuration,
            data = data(
                text(
                    id = "text",
                    text = "abc",
                    images = listOf(inlineImage(intExpression("@{image_position}"))),
                )
            ),
        )

        assertEquals("\u2060abc", renderedText())

        position.set(3)

        assertEquals("abc\u2060\u2060", renderedText())
    }

    @Test
    fun `indexing direction changes image position`() {
        val isReversed = Variable.BooleanVariable("is_reversed", false)
        variableController.declare(isReversed)
        rule.setContent(
            configuration = configuration,
            data = data(
                text(
                    id = "text",
                    text = "abc",
                    images = listOf(
                        inlineImage(
                            start = constant(1L),
                            indexingDirection = indexingDirectionExpression(
                                "@{is_reversed ? 'reversed' : 'normal'}"
                            ),
                        )
                    ),
                )
            ),
        )

        assertEquals("a\u2060\u2060bc", renderedText())

        isReversed.set(true)

        assertEquals("ab\u2060\u2060c", renderedText())
    }

    @Test
    fun `image with start beyond the integer range is not inserted`() {
        rule.setContent(
            configuration = configuration,
            data = data(
                text(
                    id = "text",
                    text = "abc",
                    images = listOf(inlineImage(constant(4_294_967_296L))),
                )
            ),
        )

        assertEquals("abc", renderedText())
    }

    @Test
    fun `image size changes layout height`() {
        val imageSize = Variable.IntegerVariable("image_size", 8)
        variableController.declare(imageSize)
        val size = DivFixedSize(value = intExpression("@{image_size}"))
        rule.setContent(
            configuration = configuration,
            data = data(
                text(
                    id = "text",
                    text = "abc",
                    images = listOf(
                        inlineImage(
                            start = constant(1L),
                            height = size,
                            width = size,
                        )
                    ),
                )
            ),
        )

        val smallImageHeight = renderedHeight()

        imageSize.set(40)

        assertTrue(renderedHeight() > smallImageHeight)
    }

    @Test
    fun `image request changes only when url changes`() {
        val position = Variable.IntegerVariable("image_position", 0)
        val urlIndex = Variable.IntegerVariable("image_url_index", 0)
        variableController.declare(position)
        variableController.declare(urlIndex)
        val isVisible = mutableStateOf(true)
        val data = data(
            text(
                id = "text",
                text = "abc",
                images = listOf(
                    inlineImage(
                        start = intExpression("@{image_position}"),
                        url = uriExpression(
                            "@{image_url_index == 0 ? " +
                                "'https://divkit.tech/first.png' : " +
                                "'https://divkit.tech/second.png'}"
                        ),
                    )
                ),
            )
        )
        rule.setContentWithDivContext(configuration) {
            if (isVisible.value) {
                DivView(data)
            }
        }

        rule.waitUntil { imageLoaderConfiguration.capturedRequests.size == 1 }

        position.set(3)
        rule.waitForIdle()
        assertEquals(1, imageLoaderConfiguration.capturedRequests.size)

        urlIndex.set(1)
        rule.waitForIdle()
        rule.waitUntil { imageLoaderConfiguration.capturedRequests.size == 2 }

        rule.runOnIdle { isVisible.value = false }
        rule.waitForIdle()
        urlIndex.set(0)
        rule.waitForIdle()
        assertEquals(2, imageLoaderConfiguration.capturedRequests.size)
        assertEquals(
            listOf(
                "https://divkit.tech/first.png",
                "https://divkit.tech/second.png",
            ),
            imageLoaderConfiguration.capturedRequests.map { it.data.toString() },
        )
    }

    @Test
    fun `accessibility type none hides inline image from text semantics`() {
        rule.setContent(
            configuration = configuration,
            data = data(
                text(
                    id = "text",
                    text = "abc",
                    images = listOf(
                        inlineImage(
                            start = constant(0L),
                            url = constant(Url.createUnchecked("https://divkit.tech/image.png")),
                            accessibility = DivText.Image.Accessibility(
                                type = DivText.Image.Accessibility.Type.NONE,
                            ),
                        )
                    ),
                )
            ),
        )

        assertEquals("\u2060abc", renderedText())
        rule.onNodeWithTag("text").assert(!keyIsDefined(SemanticsProperties.Role))
    }

    @Test
    fun `accessibility description and type are applied to inline image`() {
        rule.setContent(
            configuration = configuration,
            data = data(
                text(
                    id = "text",
                    text = "abcde",
                    images = DivText.Image.Accessibility.Type.entries.mapIndexed { index, type ->
                        inlineImage(
                            start = constant(index.toLong()),
                            url = constant(Url.createUnchecked("https://divkit.tech/$index.png")),
                            accessibility = DivText.Image.Accessibility(
                                description = constant(type.name),
                                type = type,
                            ),
                        )
                    },
                )
            ),
        )

        rule.onNodeWithContentDescription("NONE", useUnmergedTree = true)
            .assert(!keyIsDefined(SemanticsProperties.Role))
        rule.onNodeWithContentDescription("TEXT", useUnmergedTree = true)
            .assert(!keyIsDefined(SemanticsProperties.Role))
        rule.onNodeWithContentDescription("BUTTON", useUnmergedTree = true)
            .assert(hasRole(Role.Button))
        rule.onNodeWithContentDescription("IMAGE", useUnmergedTree = true)
            .assert(hasRole(Role.Image))
        rule.onNodeWithContentDescription("AUTO", useUnmergedTree = true)
            .assert(hasRole(Role.Image))
    }

    @Test
    fun `accessibility description reacts without an image request`() {
        val description = Variable.StringVariable("image_description", "First")
        variableController.declare(description)
        rule.setContent(
            configuration = configuration,
            data = data(
                text(
                    id = "text",
                    text = "abc",
                    images = listOf(
                        inlineImage(
                            start = constant(0L),
                            accessibility = DivText.Image.Accessibility(
                                description = expression("@{image_description}"),
                            ),
                        )
                    ),
                )
            ),
        )

        rule.onNodeWithContentDescription("First", useUnmergedTree = true)
            .assert(hasRole(Role.Image))

        description.set("Second")

        rule.onNodeWithContentDescription("Second", useUnmergedTree = true)
            .assert(hasRole(Role.Image))
        assertEquals(emptyList(), imageLoaderConfiguration.capturedRequests)
    }

    @Test
    fun `baseline offset reserves shifted image bounds`() {
        val offset = Variable.DoubleVariable("baseline_offset", 0.0)
        variableController.declare(offset)
        rule.setContent(
            configuration = configuration,
            data = data(textWithImage(baselineOffset = doubleExpression("@{baseline_offset}"))),
        )

        val zeroOffsetHeight = renderedHeight()

        offset.set(10.0)
        val positiveOffsetHeight = renderedHeight()

        offset.set(-15.0)
        val negativeOffsetHeight = renderedHeight()

        assertTrue(positiveOffsetHeight > zeroOffsetHeight)
        assertTrue(negativeOffsetHeight > zeroOffsetHeight)
    }

    @Test
    fun `line height constrains baseline offset`() {
        val offset = Variable.DoubleVariable("baseline_offset", 0.0)
        variableController.declare(offset)
        rule.setContent(
            configuration = configuration,
            data = data(
                textWithImage(
                    baselineOffset = doubleExpression("@{baseline_offset}"),
                    lineHeight = 20,
                )
            ),
        )

        val zeroOffsetHeight = renderedHeight()

        offset.set(10.0)
        val positiveOffsetHeight = renderedHeight()

        offset.set(-15.0)
        val negativeOffsetHeight = renderedHeight()

        assertEquals(zeroOffsetHeight, positiveOffsetHeight)
        assertEquals(zeroOffsetHeight, negativeOffsetHeight)
    }

    @Test
    fun `images follow builder data`() {
        val positions = Variable.ArrayVariable("positions", jsonArray(jsonObject("pos" to 0)))
        variableController.declare(positions)
        rule.setContent(
            configuration = configuration,
            data = data(textWithImageBuilder(imageBuilder(arrayExpression("@{positions}")))),
        )

        positions.set(jsonArray(jsonObject("pos" to 3)))

        assertEquals("abc\u2060\u2060", renderedText())
    }

    @Test
    fun `builder images replace static images`() {
        rule.setContent(
            configuration = configuration,
            data = data(
                textWithImageBuilder(
                    imageBuilder = imageBuilder(constant(jsonArray(jsonObject("pos" to 3)))),
                    images = listOf(inlineImage(constant(0L))),
                )
            ),
        )

        assertEquals("abc\u2060\u2060", renderedText())
    }

    @Test
    fun `builder selector reacts to card variable`() {
        val isShown = Variable.BooleanVariable("is_shown", false)
        variableController.declare(isShown)
        rule.setContent(
            configuration = configuration,
            data = data(
                textWithImageBuilder(
                    imageBuilder(
                        data = constant(jsonArray(jsonObject("pos" to 3))),
                        selector = booleanExpression("@{is_shown}"),
                    )
                )
            ),
        )

        isShown.set(true)

        assertEquals("abc\u2060\u2060", renderedText())
    }

    @Test
    fun `builder image reads its data element`() {
        rule.setContent(
            configuration = configuration,
            data = data(
                textWithImageBuilder(
                    imageBuilder(
                        data = constant(jsonArray(jsonObject("pos" to 0, "title" to "Star"))),
                        image = inlineImage(
                            start = intExpression("@{it.getInteger('pos')}"),
                            accessibility = DivText.Image.Accessibility(
                                description = expression("@{it.getString('title')}"),
                            ),
                        ),
                    )
                )
            ),
        )

        rule.onNodeWithContentDescription("Star", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `replaced card exposes builder element under new data element name`() {
        val elements = constant(jsonArray(jsonObject("pos" to 0, "title" to "Star")))
        fun card(dataElementName: String) = data(
            textWithImageBuilder(
                imageBuilder(
                    data = elements,
                    dataElementName = dataElementName,
                    image = inlineImage(
                        start = constant(0L),
                        accessibility = DivText.Image.Accessibility(
                            description = expression("@{$dataElementName.getString('title')}"),
                        ),
                    ),
                )
            )
        )
        val currentData = mutableStateOf(card("it"))
        rule.setContentWithDivContext(configuration) {
            DivView(currentData.value)
        }
        rule.onNodeWithContentDescription("Star", useUnmergedTree = true).assertExists()

        rule.runOnIdle { currentData.value = card("row") }

        rule.onNodeWithContentDescription("Star", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `builder element without matching prototype adds no image`() {
        val elements = jsonArray(
            jsonObject("pos" to 0, "kind" to "chess"),
            jsonObject("pos" to 3, "kind" to "star"),
        )
        rule.setContent(
            configuration = configuration,
            data = data(
                textWithImageBuilder(
                    imageBuilder(
                        data = constant(elements),
                        selector = booleanExpression("@{it.getString('kind') == 'star'}"),
                    )
                )
            ),
        )

        assertEquals("abc\u2060\u2060", renderedText())
    }

    private fun renderedText(): String {
        rule.waitForIdle()
        return rule.onNodeWithTag("text")
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .single()
            .text
    }

    private fun renderedHeight(): Int {
        rule.waitForIdle()
        return rule.onNodeWithTag("text").fetchSemanticsNode().size.height
    }

    private fun inlineImage(
        start: Expression<Long>,
        accessibility: DivText.Image.Accessibility? = null,
        url: Expression<Url> = constant(Url.createUnchecked("empty://")),
        baselineOffset: Expression<Double>? = null,
        height: DivFixedSize = DivFixedSize(value = constant(20L)),
        indexingDirection: Expression<DivText.Image.IndexingDirection> =
            constant(DivText.Image.IndexingDirection.NORMAL),
        width: DivFixedSize = DivFixedSize(value = constant(20L)),
    ) = DivText.Image(
        accessibility = accessibility,
        baselineOffset = baselineOffset,
        height = height,
        indexingDirection = indexingDirection,
        start = start,
        url = url,
        width = width,
    )

    private fun imageBuilder(
        data: Expression<JsonArray>,
        selector: Expression<Boolean> = constant(true),
        image: DivText.Image = inlineImage(intExpression("@{it.getInteger('pos')}")),
        dataElementName: String = "it",
    ) = DivText.ImageBuilder(
        data = data,
        dataElementName = dataElementName,
        prototypes = listOf(DivText.ImageBuilder.Prototype(image = image, selector = selector)),
    )

    private fun textWithImageBuilder(
        imageBuilder: DivText.ImageBuilder,
        images: List<DivText.Image>? = null,
    ) = text(
        id = "text",
        imageBuilder = imageBuilder,
        images = images,
        text = constant("abc"),
    )

    private fun indexingDirectionExpression(
        expression: String,
    ): Expression<DivText.Image.IndexingDirection> {
        return MutableExpression(
            expressionKey = "test",
            rawExpression = expression,
            converter = DivText.Image.IndexingDirection::fromString,
            validator = { true },
            valueConversion = ExpressionValueConversion.DEFAULT,
            evaluationErrorHandler = throwingErrorHandler,
            typeHelper = TypeHelper.from(default = DivText.Image.IndexingDirection.NORMAL) {
                it is DivText.Image.IndexingDirection
            },
        )
    }

    private fun textWithImage(
        baselineOffset: Expression<Double>,
        lineHeight: Long? = null,
    ): Div {
        val text = text(
            fontSize = 16,
            id = "text",
            images = listOf(
                inlineImage(
                    start = constant(1L),
                    baselineOffset = baselineOffset,
                )
            ),
            text = constant("abc"),
        ) as Div.Text
        return Div.Text(
            text.value.copy(lineHeight = lineHeight?.let(::constant))
        )
    }
}

private fun hasRole(role: Role) =
    SemanticsMatcher.expectValue(SemanticsProperties.Role, role)
