package com.yandex.div.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.model.Div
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
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivViewWithTriggersTest {

    @get:Rule
    val rule = createComposeRule()

    private val variableController = DivVariableController()
    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = this@DivViewWithTriggersTest.variableController
    }

    @Test
    fun `initially gone child without local variables becomes visible from its trigger`() {
        val condition = Variable.BooleanVariable("condition", false)
        val hidden = Variable.BooleanVariable("hidden", true)
        variableController.declare(condition, hidden)
        setContent(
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

        rule.onNodeWithText("item").assertIsDisplayed()
    }

    @Test
    fun `static child trigger resumes once after returning to composition`() {
        val condition = Variable.BooleanVariable("condition", false)
        val counter = Variable.IntegerVariable("counter", 0)
        variableController.declare(condition, counter)
        val child = text(
            text = "item",
            triggers = listOf(
                trigger(
                    condition = "@{condition}",
                    action = action(
                        typed = setVariableAction(
                            name = "counter",
                            value = typedValue(intExpression("@{counter + 1}"))
                        )
                    )
                )
            )
        )
        val card = data(container(items = listOf(child)))
        var shown by mutableStateOf(true)
        rule.setContentWithDivContext(configuration) {
            if (shown) DivView(data = card)
        }
        rule.runOnIdle { shown = false }
        rule.runOnIdle { shown = true }

        rule.runOnIdle { condition.set(true) }

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `card trigger changes the scope in the state chosen during composition`() {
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
                action(scopeId = "target", typed = setVariableAction("label", typedValue("After"))),
            ),
        )

        rule.setContent(
            configuration = configuration,
            data = data(content, triggers = listOf(initialTrigger)),
        )

        rule.onNodeWithTag("target").assertTextEquals("After")
    }

    private fun setContent(content: Div) {
        rule.setContent(configuration = configuration, data = data(content))
    }
}
