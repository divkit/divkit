package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonSkippableComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.extensions.DivExtensionEnvironment
import com.yandex.div.compose.extensions.DivExtensionHandler
import com.yandex.div.model.Div
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivExtension
import com.yandex.div.model.DivVariable
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.color
import com.yandex.div.test.model.colorExpression
import com.yandex.div.test.model.container
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.solidBackground
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.visibilityExpression
import kotlin.test.Test
import kotlin.test.assertEquals
import com.yandex.div.core.type.Color as DivColor

@OptIn(ExperimentalTestApi::class)
class DivViewRecompositionCountTest : ComposeTestBase() {
    private val background = Variable.ColorVariable(
        name = "background",
        defaultValue = DivColor.create(0)
    )
    private val counter = Variable.IntegerVariable(name = "counter", defaultValue = 0)

    private val variableController = DivVariableController().apply {
        putOrUpdate(background, counter)
    }

    private val compositionCounterExtensionHandler = CompositionCounterExtensionHandler()

    private val configuration = divConfiguration {
        extensionHandlers = mapOf("composition_counter" to compositionCounterExtensionHandler)
        reporter = TestReporter()
        variableController = this@DivViewRecompositionCountTest.variableController
    }

    @Test
    fun `every node is composed once on initial composition`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                extensions = compositionCounter("container"),
                items = listOf(
                    text(
                        extensions = compositionCounter("item1"),
                        text = expression("@{counter}")
                    ),
                    text(
                        extensions = compositionCounter("item2"),
                        text = "Item 2"
                    )
                )
            )
        )

        assertCompositions(
            "container" to 1,
            "item1" to 1,
            "item2" to 1
        )
    }

    @Test
    fun `items without menus are not recomposed when container becomes invisible`() =
        runComposeUiTest {
            val visibility = Variable.StringVariable("visibility", "visible")
            variableController.declare(visibility)
            setDivContent(
                configuration,
                container(
                    visibility = visibilityExpression("@{visibility}"),
                    items = listOf(text(extensions = compositionCounter("item"), text = "Item")),
                )
            )

            runOnIdle { visibility.setValueDirectly("invisible") }
            waitForIdle()

            assertCompositions("item" to 1)
        }

    @Test
    fun `only affected item is recomposed when background color is changed`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                extensions = compositionCounter("container"),
                items = listOf(
                    text(
                        extensions = compositionCounter("item1"),
                        backgrounds = listOf(solidBackground(colorExpression("@{background}"))),
                        text = "Item 1"
                    ),
                    container(
                        extensions = compositionCounter("inner_container"),
                        items = listOf(
                            text(
                                extensions = compositionCounter("item2"),
                                text = "Item 2"
                            )
                        )
                    )
                )
            )
        )

        background.set(color(0xFFAABBCC))
        waitForIdle()

        assertCompositions(
            "container" to 1,
            "item1" to 2,
            "inner_container" to 1,
            "item2" to 1
        )
    }

    @Test
    fun `whole text node is not recomposed when text is changed`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                extensions = compositionCounter("container"),
                items = listOf(
                    text(
                        extensions = compositionCounter("item1"),
                        text = expression("@{counter}")
                    ),
                    text(
                        extensions = compositionCounter("item2"),
                        text = "Item 2"
                    )
                )
            )
        )

        counter.set(1)
        waitForIdle()

        // The text is read in the composition of the text view, so the element node itself is left
        // alone.
        assertCompositions(
            "container" to 1,
            "item1" to 1,
            "item2" to 1
        )
    }

    @Test
    fun `nothing is recomposed when unused variable is changed`() = runComposeUiTest {
        val unused = Variable.IntegerVariable(name = "unused", defaultValue = 0)
        variableController.putOrUpdate(unused)

        setDivContent(
            configuration,
            container(
                extensions = compositionCounter("container"),
                items = listOf(
                    text(
                        extensions = compositionCounter("item"),
                        backgrounds = listOf(solidBackground(colorExpression("@{background}"))),
                        text = "Item"
                    )
                )
            )
        )

        unused.set(1)
        waitForIdle()

        assertCompositions(
            "container" to 1,
            "item" to 1
        )
    }

    @Test
    fun `items are not recomposed when container margins are changed`() = runComposeUiTest {
        val margin = Variable.IntegerVariable(name = "margin", defaultValue = 0)
        variableController.putOrUpdate(margin)

        setDivContent(
            configuration,
            container(
                extensions = compositionCounter("container"),
                margins = DivEdgeInsets(
                    start = intExpression("@{margin}"),
                    end = intExpression("@{margin}")
                ),
                items = listOf(
                    text(
                        extensions = compositionCounter("item"),
                        text = "Item"
                    )
                )
            )
        )

        margin.set(10)
        waitForIdle()

        assertCompositions(
            "container" to 2,
            "item" to 1
        )
    }

    @Test
    fun `item_builder items are not recomposed when container margins are changed`() =
        runComposeUiTest {
            val margin = Variable.IntegerVariable(name = "margin", defaultValue = 0)
            variableController.putOrUpdate(margin)

            setDivContent(
                configuration,
                container(
                    extensions = compositionCounter("container"),
                    itemBuilder = itemBuilder(
                        data = jsonArray(jsonObject()),
                        prototypes = listOf(
                            prototype(
                                div = text(
                                    extensions = compositionCounter("item"),
                                    text = "Item"
                                )
                            )
                        )
                    ),
                    margins = DivEdgeInsets(
                        start = intExpression("@{margin}"),
                        end = intExpression("@{margin}")
                    )
                )
            )

            margin.set(10)
            waitForIdle()

            assertCompositions(
                "container" to 2,
                "item" to 1
            )
        }

    @Test
    fun `static gallery item is not recomposed when item_spacing is changed`() = runComposeUiTest {
        setDivContent(configuration, galleryWithSpacing(variables = null))

        counter.set(10)
        waitForIdle()

        assertCompositions(
            "gallery" to 1,
            "item" to 1
        )
    }

    @Test
    fun `scoped static gallery item is not recomposed when item_spacing is changed`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                galleryWithSpacing(variables = listOf(variable("local", "value")))
            )

            counter.set(10)
            waitForIdle()

            assertCompositions(
                "gallery" to 1,
                "item" to 1
            )
        }

    @Test
    fun `gallery item_builder item is not recomposed when item_spacing is changed`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                gallery(
                    extensions = compositionCounter("gallery"),
                    itemBuilder = itemBuilder(
                        data = jsonArray(jsonObject()),
                        prototypes = listOf(
                            prototype(
                                div = text(
                                    extensions = compositionCounter("item"),
                                    text = "Item"
                                )
                            )
                        )
                    ),
                    itemSpacing = intExpression("@{counter}")
                )
            )

            counter.set(10)
            waitForIdle()

            assertCompositions(
                "gallery" to 1,
                "item" to 1
            )
        }

    @Test
    fun `pager item_builder page is not recomposed when item_spacing is changed`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                pager(
                    extensions = compositionCounter("pager"),
                    height = fixed(100),
                    itemBuilder = itemBuilder(
                        data = jsonArray(jsonObject()),
                        prototypes = listOf(
                            prototype(
                                div = text(
                                    extensions = compositionCounter("item"),
                                    text = "Item"
                                )
                            )
                        )
                    ),
                    itemSpacing = intExpression("@{counter}")
                )
            )

            counter.set(10)
            waitForIdle()

            assertCompositions(
                "pager" to 1,
                "item" to 1
            )
        }

    @Test
    fun `items are not recomposed when container background is changed`() = runComposeUiTest {
        setDivContent(
            configuration,
            container(
                extensions = compositionCounter("container"),
                backgrounds = listOf(solidBackground(colorExpression("@{background}"))),
                items = listOf(
                    text(
                        extensions = compositionCounter("item"),
                        text = "Item"
                    )
                )
            )
        )

        background.set(color(0xFFAABBCC))
        waitForIdle()

        assertCompositions(
            "container" to 2,
            "item" to 1
        )
    }

    @Test
    fun `element with action with animation is recomposed once on touch input`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                text(
                    action = action(id = "button"),
                    extensions = compositionCounter("button"),
                    text = "Button"
                )
            )

            assertCompositions("button" to 1)

            val button = onNodeWithText("Button")
            button.performTouchInput { down(position = center) }
            waitForIdle()

            assertCompositions("button" to 2)

            button.performTouchInput { up() }
            waitForIdle()

            assertCompositions("button" to 3)
        }

    private fun galleryWithSpacing(variables: List<DivVariable>?): Div = gallery(
        extensions = compositionCounter("gallery"),
        itemSpacing = intExpression("@{counter}"),
        items = listOf(
            text(
                extensions = compositionCounter("item"),
                text = "Item",
                variables = variables
            )
        )
    )


    private fun assertCompositions(vararg expected: Pair<String, Int>) {
        assertEquals(expected.toMap(), compositionCounterExtensionHandler.compositions)
    }
}

private class CompositionCounterExtensionHandler : DivExtensionHandler {
    private val _compositions = mutableMapOf<String, Int>()
    val compositions: Map<String, Int> = _compositions

    // Skipping is disabled so that the counter reflects the composition of the div node it is
    // attached to and not the stability of its own parameters.
    @Composable
    @NonSkippableComposable
    override fun Content(
        modifier: Modifier,
        environment: DivExtensionEnvironment,
        content: @Composable (modifier: Modifier) -> Unit
    ) {
        val name = requireNotNull(environment.extension.params?.getString("name"))
        SideEffect {
            _compositions[name] = (_compositions[name] ?: 0) + 1
        }
        content(modifier)
    }
}

private fun compositionCounter(name: String): List<DivExtension> {
    return listOf(
        DivExtension(
            id = "composition_counter",
            params = jsonObject("name" to name)
        )
    )
}
