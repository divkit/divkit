package com.yandex.div.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.model.Div
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivData
import com.yandex.div.model.DivState
import com.yandex.div.model.DivVisibility
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.containerSeparator
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.visibilityExpression
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivViewTest : ComposeTestBase() {
    private val reporter = TestReporter()
    private val variableController = DivVariableController()

    private val configuration = divConfiguration {
        reporter = this@DivViewTest.reporter
        variableController = this@DivViewTest.variableController
    }

    @Test
    fun `error is reported if data is empty`() = runComposeUiTest {
        reporter.failOnError = false

        setDivContent(
            configuration = configuration,
            data = DivData(
                logId = "test",
                states = emptyList()
            )
        )

        assertEquals("Empty data", reporter.lastError)
    }

    @Test
    fun `error is reported when DivViewContext is used in another composition`() =
        runComposeUiTest {
            reporter.failOnError = false

            val data = data(text(text = "Hello!"))

            setContentWithDivContext(configuration) {
                Column {
                    DivView(data)
                    DivView(data)
                }
            }
            waitForIdle()

            assertEquals(
                listOf(
                    "DivViewContext is already used in another composition. " +
                        "This may lead to undefined behavior."
                ),
                reporter.errors
            )
        }

    @Test
    fun `simple text is displayed`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(text = constant("Hello!"))
        )

        onNodeWithText("Hello!").assertIsDisplayed()
    }

    @Test
    fun `text with expression is displayed`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(text = expression("value = @{counter}")),
            variables = listOf(variable("counter", 10))
        )

        onNodeWithText("value = 10").assertIsDisplayed()
    }

    @Test
    fun `text with visibility=gone is not displayed`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(id = "title", text = "Hello!", visibility = constant(DivVisibility.GONE))
        )

        onNodeWithTag("title").assertDoesNotExist()
    }

    @Test
    fun `text disappears when visibility changes to gone`() = runComposeUiTest {
        val visibility = Variable.StringVariable("visibility", "visible")
        variableController.declare(visibility)

        setDivContent(
            configuration,
            text(
                id = "title",
                text = "Hello!",
                visibility = visibilityExpression("@{visibility}")
            )
        )

        onNodeWithTag("title").assertIsDisplayed()

        visibility.set("gone")

        onNodeWithTag("title").assertDoesNotExist()
    }

    @Test
    fun `text with host variable is displayed`() = runComposeUiTest {
        variableController.declare(Variable.IntegerVariable("counter", 10))

        setDivContent(
            configuration,
            text(text = expression("value = @{counter}"))
        )

        onNodeWithText("value = 10").assertIsDisplayed()
    }

    @Test
    fun `card variable shadows host variable`() = runComposeUiTest {
        variableController.declare(Variable.IntegerVariable("counter", 10))

        setDivContent(
            configuration,
            text(text = expression("value = @{counter}")),
            variables = listOf(variable("counter", 20))
        )

        onNodeWithText("value = 20").assertIsDisplayed()
    }

    @Test
    fun `local variable shadows card variable`() = runComposeUiTest {
        setDivContent(
            configuration,
            text(
                text = expression("value = @{counter}"),
                variables = listOf(variable("counter", 20))
            ),
            variables = listOf(variable("counter", 10))
        )

        onNodeWithText("value = 20").assertIsDisplayed()
    }

    @Test
    fun `container resolves the visibility of a child in the scope of the child`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    items = listOf(
                        text(
                            id = "title",
                            text = "Hello!",
                            variables = listOf(variable("hidden", false)),
                            visibility = visibilityExpression("@{hidden ? 'gone' : 'visible'}")
                        )
                    )
                ),
                variables = listOf(variable("hidden", true))
            )

            onNodeWithTag("title").assertIsDisplayed()
        }

    @Test
    fun `scoped static child observes current visibility when returning to composition`() =
        runComposeUiTest {
            val active = Variable.StringVariable("active", "list")
            val visibility = Variable.StringVariable("visibility", "visible")
            variableController.declare(active, visibility)
            val list = container(
                items = listOf(
                    text(text = "list"),
                    // A local variable keeps the child scope alive across compositions.
                    text(
                        id = "item",
                        text = "item",
                        variables = listOf(variable("local", "item")),
                        visibility = visibilityExpression("@{visibility}")
                    )
                )
            )
            setDivContent(configuration, switchable(list))
            onNodeWithTag("item").assertIsDisplayed()
            active.set("empty")
            onNodeWithText("empty").assertIsDisplayed()
            visibility.set("gone")

            active.set("list")

            onNodeWithText("list").assertIsDisplayed()
            onNodeWithTag("item").assertDoesNotExist()
        }

    @Test
    fun `separator and unscoped sibling observe parent variable shadowed by a scoped child`() =
        runComposeUiTest {
            val gap = Variable.IntegerVariable("gap", 4)
            variableController.declare(gap)
            setDivContent(
                configuration,
                container(
                    orientation = DivContainer.Orientation.HORIZONTAL,
                    items = listOf(
                        text(
                            text = expression("@{gap}"),
                            variables = listOf(variable("gap", 100L)),
                            width = fixed(10)
                        ),
                        text(id = "sibling", text = expression("@{gap}"), width = fixed(30))
                    ),
                    separator = containerSeparator(width = intExpression("@{gap}"))
                )
            )
            waitForIdle()

            gap.set(16)

            // A 10 dp item and a 16 dp separator precede the sibling.
            onNodeWithTag("sibling")
                .assertTextEquals("16")
                .assertLeftPositionInRootIsEqualTo(26.dp)
        }

    @Test
    fun `text changes when host variable changes`() = runComposeUiTest {
        val variable = Variable.IntegerVariable("counter", 10)
        variableController.declare(variable)

        setDivContent(
            configuration,
            text(text = expression("value = @{counter}"))
        )

        variable.set(20)

        onNodeWithText("value = 20").assertIsDisplayed()
    }
}

private fun switchable(content: Div): Div = state(
    id = "switch",
    stateIdVariable = "active",
    states = listOf(
        DivState.State(div = content, stateId = "list"),
        DivState.State(div = text(text = "empty"), stateId = "empty")
    )
)
