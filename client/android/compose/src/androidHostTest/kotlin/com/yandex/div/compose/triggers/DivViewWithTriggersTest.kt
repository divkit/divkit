package com.yandex.div.compose.triggers

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.model.DivTrigger
import com.yandex.div.model.DivVariable
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.text
import com.yandex.div.test.model.trigger
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.variable
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivViewWithTriggersTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val variableController = DivVariableController()

    private val activity: ComponentActivity
        get() = rule.activity

    private lateinit var divContext: DivContext

    @BeforeTest
    fun setUp() {
        divContext = DivContext(
            baseContext = activity,
            configuration = divConfiguration {
                reporter = TestReporter()
                variableController = this@DivViewWithTriggersTest.variableController
            }
        )
    }

    @Test
    fun `text changes when trigger is triggered`() {
        val condition = Variable.BooleanVariable("condition", false)
        variableController.declare(condition)

        setContent(
            text(
                id = "title",
                text = expression("@{text}")
            ),
            triggers = listOf(
                trigger(
                    action = action(url = "div-action://set_variable?name=text&value=new text"),
                    condition = "@{condition}"
                )
            ),
            variables = listOf(variable("text", "initial text"))
        )

        rule.onNodeWithTag("title").assertTextEquals("initial text")

        condition.set(true)

        rule.onNodeWithTag("title").assertTextEquals("new text")
    }

    @Test
    fun `initially true trigger updates a card variable`() {
        setContent(
            text(id = "title", text = expression("@{text}")),
            triggers = listOf(
                trigger(
                    action = action(url = "div-action://set_variable?name=text&value=new text"),
                    condition = "@{true}",
                )
            ),
            variables = listOf(variable("text", "initial text")),
        )

        rule.onNodeWithTag("title").assertTextEquals("new text")
    }

    @Test
    fun `text changes when local trigger is triggered`() {
        val condition = Variable.BooleanVariable("condition", false)
        variableController.declare(condition)

        setContent(
            text(
                id = "title",
                text = expression("@{text}"),
                triggers = listOf(
                    trigger(
                        action = action(url = "div-action://set_variable?name=text&value=new text"),
                        condition = "@{condition}"
                    )
                ),
                variables = listOf(variable("text", "initial text"))
            )
        )

        rule.onNodeWithTag("title").assertTextEquals("initial text")

        condition.set(true)

        rule.onNodeWithTag("title").assertTextEquals("new text")
    }

    @Test
    fun `does not trigger after leaving composition`() {
        val condition = Variable.BooleanVariable("condition", false)
        val counter = Variable.IntegerVariable("counter", 1)
        variableController.declare(condition, counter)

        setContent(
            text(
                id = "title",
                text = expression("counter = @{counter}")
            ),
            triggers = listOf(
                trigger(
                    action = action(
                        typed = setVariableAction(
                            name = "counter",
                            value = typedValue(intExpression("@{counter + 1}"))
                        )
                    ),
                    condition = "@{condition}"
                )
            )
        )

        activity.setContentView(View(activity))
        condition.set(true)

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `does not trigger (local) after leaving composition`() {
        val condition = Variable.BooleanVariable("condition", false)
        val counter = Variable.IntegerVariable("counter", 1)
        variableController.declare(condition, counter)

        setContent(
            text(
                id = "title",
                text = expression("counter = @{counter}"),
                triggers = listOf(
                    trigger(
                        action = action(
                            typed = setVariableAction(
                                name = "counter",
                                value = typedValue(intExpression("@{counter + 1}"))
                            )
                        ),
                        condition = "@{condition}"
                    )
                )
            )
        )

        activity.setContentView(View(activity))
        condition.set(true)

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `does not trigger when reentering composition and condition is not changed`() {
        val condition = Variable.BooleanVariable("condition", false)
        val counter = Variable.IntegerVariable("counter", 1)
        variableController.declare(condition, counter)

        val data = data(
            text(
                id = "title",
                text = expression("counter = @{counter}")
            ),
            triggers = listOf(
                trigger(
                    action = action(
                        typed = setVariableAction(
                            name = "counter",
                            value = typedValue(intExpression("@{counter + 1}"))
                        )
                    ),
                    condition = "@{condition}"
                )
            )
        )
        setContent(data)

        condition.set(true)
        assertEquals(2L, counter.getValue())

        activity.setContentView(View(activity))
        setContent(data)

        assertEquals(2L, counter.getValue())
    }

    private fun setContent(
        content: Div,
        triggers: List<DivTrigger>? = null,
        variables: List<DivVariable>? = null
    ) {
        setContent(data(content, triggers = triggers, variables = variables))
    }

    private fun setContent(data: DivData) {
        activity.setContentView(
            ComposeView(divContext.component.baseContext).apply {
                setContent {
                    CompositionLocalProvider(LocalDivContext provides divContext) {
                        DivView(data)
                    }
                }
            }
        )
    }
}
