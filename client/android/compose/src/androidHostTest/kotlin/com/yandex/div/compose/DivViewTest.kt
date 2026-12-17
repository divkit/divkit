package com.yandex.div.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.model.Div
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivData
import com.yandex.div.model.DivState
import com.yandex.div.model.DivVariable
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
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivViewTest {

    @get:Rule
    val rule = createComposeRule()

    private val reporter = TestReporter()
    private val variableController = DivVariableController()

    private val configuration = divConfiguration {
        reporter = this@DivViewTest.reporter
        variableController = this@DivViewTest.variableController
    }

    @Test
    fun `error is reported if data is empty`() {
        reporter.failOnError = false

        rule.setContent(
            configuration = configuration,
            data = DivData(
                logId = "test",
                states = emptyList()
            )
        )

        assertEquals("Empty data", reporter.lastError)
    }

    @Test
    fun `error is reported when DivViewContext is used in another composition`() {
        reporter.failOnError = false

        val data = data(text(text = "Hello!"))

        rule.setContentWithDivContext(configuration) {
            Column {
                DivView(data)
                DivView(data)
            }
        }
        rule.waitForIdle()

        assertEquals(
            listOf("DivViewContext is already used in another composition. This may lead to undefined behavior."),
            reporter.errors
        )
    }

    @Test
    fun `simple text is displayed`() {
        setContent(
            text(text = constant("Hello!"))
        )

        rule.onNodeWithText("Hello!").assertIsDisplayed()
    }

    @Test
    fun `text with expression is displayed`() {
        setContent(
            text(text = expression("value = @{counter}")),
            variables = listOf(variable("counter", 10))
        )

        rule.onNodeWithText("value = 10").assertIsDisplayed()
    }

    @Test
    fun `text with visibility=gone is not displayed`() {
        setContent(
            text(id = "title", text = "Hello!", visibility = constant(DivVisibility.GONE))
        )

        rule.onNodeWithTag("title").assertDoesNotExist()
    }

    @Test
    fun `text disappears when visibility changes to gone`() {
        val visibility = Variable.StringVariable("visibility", "visible")
        variableController.declare(visibility)

        setContent(
            text(
                id = "title",
                text = "Hello!",
                visibility = visibilityExpression("@{visibility}")
            )
        )

        rule.onNodeWithTag("title").assertIsDisplayed()

        visibility.set("gone")

        rule.onNodeWithTag("title").assertDoesNotExist()
    }

    @Test
    fun `text with host variable is displayed`() {
        variableController.declare(Variable.IntegerVariable("counter", 10))

        setContent(
            text(text = expression("value = @{counter}"))
        )

        rule.onNodeWithText("value = 10").assertIsDisplayed()
    }

    @Test
    fun `card variable shadows host variable`() {
        variableController.declare(Variable.IntegerVariable("counter", 10))

        setContent(
            text(text = expression("value = @{counter}")),
            variables = listOf(variable("counter", 20))
        )

        rule.onNodeWithText("value = 20").assertIsDisplayed()
    }

    @Test
    fun `local variable shadows card variable`() {
        setContent(
            text(
                text = expression("value = @{counter}"),
                variables = listOf(variable("counter", 20))
            ),
            variables = listOf(variable("counter", 10))
        )

        rule.onNodeWithText("value = 20").assertIsDisplayed()
    }

    @Test
    fun `container resolves the visibility of a child in the scope of the child`() {
        setContent(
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

        rule.onNodeWithTag("title").assertIsDisplayed()
    }

    @Test
    fun `scoped static child observes current visibility when returning to composition`() {
        val active = Variable.StringVariable("active", "list")
        val visibility = Variable.StringVariable("visibility", "visible")
        variableController.declare(active, visibility)
        setContent(switchable(container(
            items = listOf(
                text(text = "list"),
                // A local variable keeps the child scope in storage that outlives the composition.
                text(
                    id = "item",
                    text = "item",
                    variables = listOf(variable("local", "item")),
                    visibility = visibilityExpression("@{visibility}")
                )
            )
        )))
        rule.onNodeWithTag("item").assertIsDisplayed()
        active.set("empty")
        rule.onNodeWithText("empty").assertIsDisplayed()
        visibility.set("gone")

        active.set("list")

        rule.onNodeWithText("list").assertIsDisplayed()
        rule.onNodeWithTag("item").assertDoesNotExist()
    }

    @Test
    fun `separator and unscoped sibling observe parent variable shadowed by a scoped child`() {
        val gap = Variable.IntegerVariable("gap", 4)
        variableController.declare(gap)
        setContent(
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
        rule.waitForIdle()

        gap.set(16)

        // A 10 dp item and a 16 dp separator precede the sibling.
        rule.onNodeWithTag("sibling")
            .assertTextEquals("16")
            .assertLeftPositionInRootIsEqualTo(26.dp)
    }

    @Test
    fun `text changes when host variable changes`() {
        val variable = Variable.IntegerVariable("counter", 10)
        variableController.declare(variable)

        setContent(
            text(text = expression("value = @{counter}"))
        )

        variable.set(20)

        rule.onNodeWithText("value = 20").assertIsDisplayed()
    }

    private fun setContent(
        content: Div,
        variables: List<DivVariable>? = null
    ) {
        rule.setContent(
            configuration = configuration,
            data = data(content, variables = variables)
        )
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
