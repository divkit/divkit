package com.yandex.div.compose.container

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.actions.DivActionData
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.actions.DivExternalActionHandler
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContent
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.model.Div
import com.yandex.div.model.DivState
import com.yandex.div.model.DivTrigger.Mode
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.arrayExpression
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import com.yandex.div.test.model.trigger
import com.yandex.div.test.model.typedValue
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivViewWithItemBuilderTriggerTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `item trigger fires once when changed data reenters composition`() {
        val elements = Variable.ArrayVariable("elements", jsonArray(jsonObject("flag" to false)))
        val active = Variable.StringVariable("active", "list")
        val controller = DivVariableController().apply { declare(elements, active) }
        val handler = TestExternalActionHandler()
        val configuration = divConfiguration {
            reporter = TestReporter()
            variableController = controller
            actionHandler = handler
        }
        val content = container(itemBuilder = itemBuilder(
            data = arrayExpression("@{elements}"),
            prototypes = listOf(prototype(id = constant("item"), div = text(
                text = "item",
                triggers = listOf(trigger(
                    condition = "@{it.getBoolean('flag')}",
                    action = action(url = "test://item-updated"),
                    mode = Mode.ON_VARIABLE,
                )),
            ))),
        ))
        rule.setContent(configuration = configuration, data = data(switchable(content)))
        rule.waitForIdle()
        active.set("empty")
        rule.waitForIdle()
        elements.set(jsonArray(jsonObject("flag" to true)))

        active.set("list")
        rule.waitForIdle()

        assertEquals(
            listOf(actionData(source = DivActionSource.TRIGGER, url = "test://item-updated")),
            handler.handledActions,
        )
    }

    @Test
    fun `item data trigger calls host after composition is applied`() {
        val elements = Variable.ArrayVariable("elements", jsonArray(jsonObject("flag" to false)))
        val controller = DivVariableController().apply { declare(elements) }
        var version by mutableIntStateOf(0)
        var appliedVersion = -1
        val actionVersions = mutableListOf<Int>()
        val configuration = divConfiguration {
            reporter = TestReporter()
            variableController = controller
            // Records which composition was applied when the host is called.
            actionHandler = object : DivExternalActionHandler {
                override fun handle(context: DivActionHandlingContext, action: DivActionData) {
                    actionVersions.add(appliedVersion)
                }
            }
        }
        val card = data(container(itemBuilder = itemBuilder(
            data = arrayExpression("@{elements}"),
            prototypes = listOf(prototype(id = constant("item"), div = text(
                text = "item",
                triggers = listOf(trigger(
                    condition = "@{it.getBoolean('flag')}",
                    action = action(url = "test://item-updated"),
                )),
            ))),
        )))
        rule.setContentWithDivContext(configuration) {
            val composedVersion = version
            SideEffect { appliedVersion = composedVersion }
            DivView(card)
        }
        rule.waitForIdle()

        rule.runOnIdle {
            version = 1
            elements.set(jsonArray(jsonObject("flag" to true)))
        }
        rule.waitForIdle()

        assertEquals(listOf(1), actionVersions)
    }

    @Test
    fun `new item trigger cannot change a variable through a removed scope`() {
        val elements = Variable.ArrayVariable("elements", jsonArray(jsonObject("old" to true)))
        val label = Variable.StringVariable("label", "before")
        val controller = DivVariableController().apply { declare(elements, label) }
        val testReporter = TestReporter().apply { failOnError = false }
        val configuration = divConfiguration {
            reporter = testReporter
            variableController = controller
        }
        val oldItem = prototype(
            div = text(id = "old_target", text = "Old item"),
            selector = booleanExpression("@{it.getBoolean('old')}"),
        )
        val newItem = prototype(div = text(
            text = "New item",
            triggers = listOf(trigger(
                condition = "@{true}",
                action = action(
                    scopeId = "old_target",
                    typed = setVariableAction("label", typedValue("changed")),
                ),
            )),
        ))
        val content = container(itemBuilder = itemBuilder(
            data = arrayExpression("@{elements}"),
            prototypes = listOf(oldItem, newItem),
        ))
        rule.setContent(configuration = configuration, data = data(content))

        rule.runOnIdle { elements.set(jsonArray(jsonObject("old" to false))) }
        rule.waitForIdle()

        assertEquals("before", label.getValue())
        assertEquals(listOf("Failed to resolve action scope 'old_target'"), testReporter.errors)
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
