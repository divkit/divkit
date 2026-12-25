package com.yandex.div.compose.triggers

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivData
import com.yandex.div.model.DivTrigger
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import com.yandex.div.test.model.trigger
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.visibilityExpression
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivViewWithTriggersTest : ComposeTestBase() {
    private val variableController = DivVariableController()
    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = this@DivViewWithTriggersTest.variableController
    }

    @Test
    fun `text changes when trigger is triggered`() = runComposeUiTest {
        assertTextChangesWhenTriggered(cardWithTextTrigger("@{condition}"))
    }

    @Test
    fun `initially true trigger updates a card variable`() = runComposeUiTest {
        setDivContent(configuration, cardWithTextTrigger("@{true}"))

        onNodeWithTag("title").assertTextEquals("new text")
    }

    @Test
    fun `text changes when local trigger is triggered`() = runComposeUiTest {
        val content = text(
            id = "title",
            text = expression("@{text}"),
            triggers = listOf(updateTextTrigger("@{condition}")),
            variables = listOf(variable("text", "initial text"))
        )

        assertTextChangesWhenTriggered(data(content))
    }

    @Test
    fun `does not trigger after leaving composition`() = runComposeUiTest {
        assertTriggerStopsAfterLeavingComposition(cardWithCounterTrigger())
    }

    @Test
    fun `local trigger stops after leaving composition`() = runComposeUiTest {
        val content = text(
            id = "title",
            text = expression("counter = @{counter}"),
            triggers = listOf(incrementCounterTrigger())
        )

        assertTriggerStopsAfterLeavingComposition(data(content))
    }

    @Test
    fun `does not trigger when reentering composition and condition is not changed`() =
        runComposeUiTest {
            val condition = Variable.BooleanVariable("condition", false)
            val counter = Variable.IntegerVariable("counter", 1)
            variableController.declare(condition, counter)
            val shown = setRemovableCard(cardWithCounterTrigger())

            runOnIdle { condition.set(true) }
            assertEquals(2L, counter.getValue())

            runOnIdle { shown.value = false }
            onNodeWithTag("title").assertDoesNotExist()
            runOnIdle { shown.value = true }

            onNodeWithTag("title").assertTextEquals("counter = 2")
            assertEquals(2L, counter.getValue())
        }

    @Test
    fun `initially gone child without local variables becomes visible from its trigger`() =
        runComposeUiTest {
            val condition = Variable.BooleanVariable("condition", false)
            val hidden = Variable.BooleanVariable("hidden", true)
            variableController.declare(condition, hidden)
            setDivContent(
                configuration,
                container(
                    items = listOf(
                        text(
                            text = "item",
                            visibility = visibilityExpression("@{hidden ? 'gone' : 'visible'}"),
                            triggers = listOf(
                                trigger(
                                    action = action(
                                        url = "div-action://set_variable?name=hidden&value=false"
                                    ),
                                    condition = "@{condition}"
                                )
                            )
                        )
                    )
                )
            )

            condition.set(true)

            onNodeWithText("item").assertIsDisplayed()
        }

    @Test
    fun `static child trigger resumes once after returning to composition`() = runComposeUiTest {
        val condition = Variable.BooleanVariable("condition", false)
        val counter = Variable.IntegerVariable("counter", 0)
        variableController.declare(condition, counter)
        val child = text(text = "item", triggers = listOf(incrementCounterTrigger()))
        val shown = setRemovableCard(data(container(items = listOf(child))))
        runOnIdle { shown.value = false }
        onNodeWithText("item").assertDoesNotExist()
        runOnIdle { shown.value = true }

        runOnIdle { condition.set(true) }

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `card trigger changes the scope in the state chosen during composition`() =
        runComposeUiTest {
            variableController.declare(Variable.StringVariable("default_id", "first"))
            val first = text(
                id = "target",
                text = expression("@{label}"),
                variables = listOf(variable("label", "Before")),
            )
            val content = state(
                id = "menu",
                defaultStateId = expression("@{default_id}"),
                states = listOf(
                    state(stateId = "first", div = first),
                    state(stateId = "second", div = text(text = "Other state")),
                ),
            )
            val initialTrigger = DivTrigger(
                condition = booleanExpression("@{true}"),
                actions = listOf(
                    action(typed = setVariableAction("default_id", typedValue("second"))),
                    action(
                        scopeId = "target",
                        typed = setVariableAction("label", typedValue("After")),
                    ),
                ),
            )

            setDivContent(
                configuration = configuration,
                data = data(content, triggers = listOf(initialTrigger)),
            )

            onNodeWithTag("target").assertTextEquals("After")
        }

    private fun ComposeUiTest.assertTextChangesWhenTriggered(card: DivData) {
        val condition = Variable.BooleanVariable("condition", false)
        variableController.declare(condition)
        setDivContent(configuration, card)
        onNodeWithTag("title").assertTextEquals("initial text")

        runOnIdle { condition.set(true) }

        onNodeWithTag("title").assertTextEquals("new text")
    }

    private fun ComposeUiTest.assertTriggerStopsAfterLeavingComposition(card: DivData) {
        val condition = Variable.BooleanVariable("condition", false)
        val counter = Variable.IntegerVariable("counter", 1)
        variableController.declare(condition, counter)
        val shown = setRemovableCard(card)
        onNodeWithTag("title").assertTextEquals("counter = 1")

        runOnIdle { shown.value = false }
        onNodeWithTag("title").assertDoesNotExist()
        runOnIdle { condition.set(true) }

        assertEquals(1L, counter.getValue())
    }

    private fun ComposeUiTest.setRemovableCard(card: DivData): MutableState<Boolean> {
        val shown = mutableStateOf(true)
        setContentWithDivContext(configuration) {
            if (shown.value) DivView(data = card)
        }
        return shown
    }

    private fun cardWithTextTrigger(condition: String): DivData = data(
        text(id = "title", text = expression("@{text}")),
        triggers = listOf(updateTextTrigger(condition)),
        variables = listOf(variable("text", "initial text"))
    )

    private fun updateTextTrigger(condition: String): DivTrigger = trigger(
        action = action(url = "div-action://set_variable?name=text&value=new text"),
        condition = condition
    )

    private fun cardWithCounterTrigger(): DivData = data(
        text(id = "title", text = expression("counter = @{counter}")),
        triggers = listOf(incrementCounterTrigger())
    )

    private fun incrementCounterTrigger(): DivTrigger = trigger(
        condition = "@{condition}",
        action = action(
            typed = setVariableAction(
                name = "counter",
                value = typedValue(intExpression("@{counter + 1}"))
            )
        )
    )
}
