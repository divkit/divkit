package com.yandex.div.compose.container

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.core.json.JsonArray
import com.yandex.div.model.Div
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivMatchParentSize
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivSizeUnitValue
import com.yandex.div.model.DivVariable
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.IntegerVariable
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.arrayExpression
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.text
import com.yandex.div.test.model.trigger
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.visibilityAction
import com.yandex.div.test.model.visibilityExpression
import com.yandex.div.test.model.wrapContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivViewWithItemBuilderTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val reporter = TestReporter()
    private val variableController = DivVariableController()

    private val configuration = divConfiguration {
        actionHandler = this@DivViewWithItemBuilderTest.actionHandler
        reporter = this@DivViewWithItemBuilderTest.reporter
        variableController = this@DivViewWithItemBuilderTest.variableController
    }

    @Test
    fun `items are built from data with element and index variables`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = container(
                itemBuilder = itemBuilder(
                    data = jsonArray(
                        jsonObject("title" to "First"),
                        jsonObject("title" to "Second")
                    ),
                    dataElementName = "item",
                    prototypes = listOf(
                        prototype(
                            div = text(text = expression("@{item.getString('title')} #@{index}")),
                            id = expression("item_@{index}")
                        )
                    )
                )
            )
        )

        onNodeWithTag("item_0").assertTextEquals("First #0")
        onNodeWithTag("item_1").assertTextEquals("Second #1")
    }

    @Test
    fun `data element named index is shadowed by the item index with a warning`() =
        runComposeUiTest {
            setDivContent(
                configuration = configuration,
                content = container(
                    itemBuilder = itemBuilder(
                        data = jsonArray(jsonObject("title" to "First")),
                        dataElementName = "index",
                        prototypes = listOf(
                            prototype(
                                div = text(text = expression("index = @{index}")),
                                id = constant("item")
                            )
                        )
                    )
                )
            )

            onNodeWithTag("item").assertTextEquals("index = 0")
            assertTrue(reporter.warnings.any { "'index'" in it }, reporter.warnings.toString())
        }

    @Test
    fun `first matching prototype is selected and elements without match are skipped`() =
        runComposeUiTest {
            setDivContent(
                configuration = configuration,
                content = container(
                    itemBuilder = itemBuilder(
                        data = jsonArray(
                            jsonObject("type" to "a"),
                            jsonObject("type" to "b"),
                            jsonObject("type" to "c")
                        ),
                        prototypes = listOf(
                            prototype(
                                div = text(text = expression("@{it.getString('type')}")),
                                id = expression("first_@{index}"),
                                selector = booleanExpression("@{it.getString('type') == 'a'}")
                            ),
                            prototype(
                                div = text(text = expression("@{it.getString('type')}")),
                                id = expression("second_@{index}"),
                                selector = booleanExpression("@{it.getString('type') == 'a'}")
                            ),
                            prototype(
                                div = text(text = expression("@{it.getString('type')}")),
                                id = expression("third_@{index}"),
                                selector = booleanExpression("@{it.getString('type') == 'b'}")
                            )
                        )
                    )
                )
            )

            onNodeWithTag("first_0").assertTextEquals("a")
            onNodeWithTag("second_0").assertDoesNotExist()
            onNodeWithTag("third_1").assertTextEquals("b")
            onNodeWithText("c").assertDoesNotExist()
        }

    @Test
    fun `prototype is reselected when a selector expression changes`() = runComposeUiTest {
        val compact = Variable.BooleanVariable("compact", false)
        variableController.declare(compact)

        setDivContent(
            configuration = configuration,
            content = container(
                itemBuilder = itemBuilder(
                    data = jsonArray(jsonObject("title" to "First")),
                    prototypes = listOf(
                        prototype(
                            div = text(text = expression("@{it.getString('title')}")),
                            id = expression("compact_@{index}"),
                            selector = booleanExpression("@{compact}")
                        ),
                        prototype(
                            div = text(text = expression("@{it.getString('title')} (full)")),
                            id = expression("full_@{index}")
                        )
                    )
                )
            )
        )

        onNodeWithTag("full_0").assertTextEquals("First (full)")
        onNodeWithTag("compact_0").assertDoesNotExist()

        compact.set(true)

        onNodeWithTag("compact_0").assertTextEquals("First")
        onNodeWithTag("full_0").assertDoesNotExist()
    }

    @Test
    fun `item_builder has priority over items`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = container(
                itemBuilder = itemBuilder(
                    data = jsonArray(jsonObject()),
                    prototypes = listOf(prototype(div = text(text = "built")))
                ),
                items = listOf(text(text = "static"))
            )
        )

        onNodeWithText("built").assertExists()
        onNodeWithText("static").assertDoesNotExist()
    }

    @Test
    fun `prototype without id keeps the element id`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = container(
                itemBuilder = itemBuilder(
                    data = jsonArray(jsonObject()),
                    prototypes = listOf(prototype(div = text(id = "element", text = "built")))
                )
            )
        )

        onNodeWithTag("element").assertTextEquals("built")
    }

    @Test
    fun `prototype id overrides the element id`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = container(
                itemBuilder = itemBuilder(
                    data = jsonArray(jsonObject()),
                    prototypes = listOf(
                        prototype(
                            div = text(id = "element", text = "built"),
                            id = constant("prototype")
                        )
                    )
                )
            )
        )

        onNodeWithTag("prototype").assertTextEquals("built")
        onNodeWithTag("element").assertDoesNotExist()
    }

    @Test
    fun `element that is not a dictionary is reported and skipped`() = runComposeUiTest {
        reporter.failOnError = false

        setDivContent(
            configuration = configuration,
            content = container(
                itemBuilder = itemBuilder(
                    data = jsonArray("oops", jsonObject("title" to "ok")),
                    prototypes = listOf(
                        prototype(div = text(text = expression("@{it.getString('title')}")))
                    )
                )
            )
        )

        // Characterization of the shared typeMismatch() message, checked by hand: one error that
        // names the position 0 and the actual type of the element.
        assertEquals(
            listOf("Item builder data at 0 position has wrong type: kotlin.String"),
            reporter.errors
        )
        onNodeWithText("ok").assertExists()
    }

    @Test
    fun `null element is reported and skipped without renumbering subsequent items`() =
        runComposeUiTest {
            reporter.failOnError = false

            setDivContent(
                configuration = configuration,
                content = container(
                    itemBuilder = itemBuilder(
                        data = JsonArray("""[null, {"title":"ok"}]"""),
                        prototypes = listOf(
                            prototype(
                                div = text(text = expression("@{it.getString('title')} #@{index}"))
                            )
                        )
                    )
                )
            )

            assertEquals(
                listOf("Item builder data at 0 position has wrong type: null"),
                reporter.errors
            )
            onNodeWithText("ok #1").assertExists()
        }

    @Test
    fun `nested builder shadows the outer data element`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = container(
                itemBuilder = itemBuilder(
                    data = jsonArray(
                        jsonObject(
                            "name" to "outer",
                            "items" to jsonArray(jsonObject("name" to "inner"))
                        )
                    ),
                    prototypes = listOf(
                        prototype(
                            div = container(
                                itemBuilder = itemBuilder(
                                    data = arrayExpression("@{getArrayFromDict(it, 'items')}"),
                                    prototypes = listOf(
                                        prototype(
                                            div = text(
                                                text = expression("@{it.getString('name')}")
                                            ),
                                            id = expression("inner_@{index}")
                                        )
                                    )
                                )
                            )
                        )
                    )
                )
            )
        )

        onNodeWithTag("inner_0").assertTextEquals("inner")
    }

    @Test
    fun `overlap builder child resolves measurement bounds and margins in its own scope`() =
        runComposeUiTest {
            setDivContent(
                configuration = configuration,
                content = container(
                    width = wrapContent(),
                    orientation = DivContainer.Orientation.OVERLAP,
                    itemBuilder = itemBuilder(
                        data = jsonArray(jsonObject("margin" to 16, "minimum_width" to 80)),
                        prototypes = listOf(
                            prototype(
                                div = text(
                                    text = constant("child"),
                                    height = fixed(20),
                                    width = DivSize.MatchParent(
                                        DivMatchParentSize(
                                            minSize = DivSizeUnitValue(
                                                value = intExpression("@{minimum_width}")
                                            )
                                        )
                                    ),
                                    margins = DivEdgeInsets(
                                        start = intExpression("@{it.getInteger('margin')}")
                                    ),
                                    variables = listOf(
                                        DivVariable.Integer(
                                            IntegerVariable(
                                                name = "minimum_width",
                                                value = intExpression(
                                                    "@{it.getInteger('minimum_width')}"
                                                )
                                            )
                                        )
                                    )
                                ),
                                id = constant("item")
                            )
                        )
                    )
                )
            )

            onNodeWithTag("item")
                .assertLeftPositionInRootIsEqualTo(16.dp)
                .assertWidthIsEqualTo(80.dp)
        }

    @Test
    fun `setting the index variable preserves the item index and updates the parent variable`() =
        runComposeUiTest {
            val index = Variable.IntegerVariable("index", 7)
            variableController.declare(index)
            setDivContent(
                configuration = configuration,
                content = container(
                    itemBuilder = itemBuilder(
                        data = jsonArray(jsonObject()),
                        prototypes = listOf(
                            prototype(
                                div = text(
                                    text = expression("index = @{index}"),
                                    variables = listOf(variable("unrelated", 1L)),
                                    action = action(
                                        url = "div-action://set_variable?name=index&value=99"
                                    )
                                ),
                                id = constant("item")
                            )
                        )
                    )
                )
            )

            onNodeWithTag("item").performClick()

            onNodeWithTag("item").assertTextEquals("index = 0")
            assertEquals(99L, index.getValue())
        }

    @Test
    fun `hidden item becomes visible when its local trigger fires`() = runComposeUiTest {
        val step = Variable.IntegerVariable("step", 0)
        variableController.declare(step)
        val hide = action(url = "div-action://set_variable?name=hidden&value=true")
        val show = action(url = "div-action://set_variable?name=hidden&value=false")
        setDivContent(
            configuration = configuration,
            content = container(
                itemBuilder = itemBuilder(
                    data = jsonArray(jsonObject()),
                    prototypes = listOf(
                        prototype(
                            div = text(
                                text = "item",
                                variables = listOf(variable("hidden", false)),
                                visibility = visibilityExpression("@{hidden ? 'gone' : 'visible'}"),
                                triggers = listOf(
                                    trigger(
                                        action = hide,
                                        condition = "@{step == 1}"
                                    ),
                                    trigger(
                                        action = show,
                                        condition = "@{step == 2}"
                                    )
                                )
                            )
                        )
                    )
                )
            )
        )
        step.set(1)
        onNodeWithText("item").assertDoesNotExist()

        step.set(2)

        onNodeWithText("item").assertExists()
    }

    @Test
    fun `nested trigger of a gone item fires`() = runComposeUiTest {
        val counter = Variable.IntegerVariable("counter", 0)
        val result = Variable.StringVariable("result", "initial")
        variableController.declare(counter, result)
        setDivContent(
            configuration = configuration,
            content = container(
                itemBuilder = itemBuilder(
                    data = jsonArray(jsonObject()),
                    prototypes = listOf(
                        prototype(
                            div = container(
                                items = listOf(
                                    text(
                                        text = "item",
                                        triggers = listOf(
                                            trigger(
                                                action = action(
                                                    url = "div-action://set_variable" +
                                                        "?name=result&value=fired"
                                                ),
                                                condition = "@{counter > 0}"
                                            )
                                        )
                                    )
                                ),
                                visibility = constant(DivVisibility.GONE)
                            )
                        )
                    )
                )
            )
        )

        counter.set(1)

        assertEquals("fired", result.getValue())
    }

    @Test
    fun `initially gone item stops triggering after removal from data`() = runComposeUiTest {
        val elements = Variable.ArrayVariable("elements", jsonArray(jsonObject()))
        val condition = Variable.BooleanVariable("condition", false)
        val result = Variable.StringVariable("result", "initial")
        variableController.declare(elements, condition, result)
        val change = action(url = "div-action://set_variable?name=result&value=changed")
        setDivContent(
            configuration = configuration,
            content = container(
                itemBuilder = itemBuilder(
                    data = arrayExpression("@{elements}"),
                    prototypes = listOf(
                        prototype(
                            div = text(
                                text = "item",
                                variables = listOf(variable("hidden", true)),
                                visibility = visibilityExpression("@{hidden ? 'gone' : 'visible'}"),
                                triggers = listOf(
                                    trigger(
                                        action = change,
                                        condition = "@{condition}"
                                    )
                                )
                            )
                        )
                    )
                )
            )
        )
        elements.set(jsonArray())
        waitForIdle()

        condition.set(true)

        assertEquals("initial", result.getValue())
    }

    @Test
    fun `wrap container renders built items in their own scope`() = runComposeUiTest {
        variableController.declare(Variable.DictVariable("it", jsonObject("title" to "card")))
        setDivContent(
            configuration = configuration,
            content = container(
                items = listOf(
                    wrapBuilder(DivContainer.Orientation.HORIZONTAL),
                    wrapBuilder(DivContainer.Orientation.VERTICAL)
                )
            )
        )

        onNodeWithTag("horizontal").assertTextEquals("horizontal")
        onNodeWithTag("vertical").assertTextEquals("vertical")
    }

    @Test
    fun `items built from one prototype log their own visibility actions`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = container(
                itemBuilder = itemBuilder(
                    data = jsonArray(jsonObject(), jsonObject()),
                    prototypes = listOf(
                        prototype(
                            div = text(
                                text = "item",
                                visibilityActions = listOf(
                                    visibilityAction(delayMs = 0)
                                        .copy(logId = expression("seen_@{index}"))
                                )
                            ),
                            id = expression("item_@{index}")
                        )
                    )
                )
            )
        )

        assertEquals(
            listOf(
                actionData(id = "seen_0", source = DivActionSource.VISIBILITY),
                actionData(id = "seen_1", source = DivActionSource.VISIBILITY)
            ),
            actionHandler.handledActions
        )
    }

    @Test
    fun `items built from one prototype count the log limit separately`() = runComposeUiTest {
        // Compose counts log_limit per element, so a log_id shared by the items logs once each.
        setDivContent(
            configuration = configuration,
            content = container(
                itemBuilder = itemBuilder(
                    data = jsonArray(jsonObject(), jsonObject()),
                    prototypes = listOf(
                        prototype(
                            div = text(
                                text = "item",
                                visibilityActions = listOf(
                                    visibilityAction(delayMs = 0, id = "seen")
                                )
                            ),
                            id = expression("item_@{index}")
                        )
                    )
                )
            )
        )

        assertEquals(
            List(2) { actionData(id = "seen", source = DivActionSource.VISIBILITY) },
            actionHandler.handledActions
        )
    }

    private fun wrapBuilder(orientation: DivContainer.Orientation): Div {
        val name = orientation.name.lowercase()
        return container(
            layoutMode = DivContainer.LayoutMode.WRAP,
            orientation = orientation,
            itemBuilder = itemBuilder(
                data = jsonArray(jsonObject("title" to name)),
                prototypes = listOf(
                    prototype(
                        div = text(text = expression("@{it.getString('title')}")),
                        id = constant(name)
                    )
                )
            )
        )
    }
}
