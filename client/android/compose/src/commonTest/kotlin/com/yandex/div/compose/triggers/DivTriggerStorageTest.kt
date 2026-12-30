package com.yandex.div.compose.triggers

import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.model.DivTrigger.Mode
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.data
import com.yandex.div.test.model.text
import com.yandex.div.test.model.trigger
import com.yandex.div.test.model.triggerModeExpression
import kotlin.test.Test
import kotlin.test.assertEquals

class DivTriggerStorageTest : ComposeTestBase() {

    private val actionHandler = TestExternalActionHandler()
    private val reporter = TestReporter()
    private val variableController = DivVariableController()
    private val configuration = divConfiguration {
        actionHandler = this@DivTriggerStorageTest.actionHandler
        reporter = this@DivTriggerStorageTest.reporter
        variableController = this@DivTriggerStorageTest.variableController
    }
    private val triggerStorage = createDivContext(configuration)
        .getViewContext(data(text(text = "Card")))
        .rootLocalComponent.triggerStorage

    @Test
    fun `not triggered before startObserving is called`() {
        triggerStorage.add(trigger(action = action, condition = "@{true}"))

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `triggered when added and condition is true`() {
        triggerStorage.startObserving()

        triggerStorage.add(trigger(action = action, condition = "@{true}"))

        assertTriggered()
    }

    @Test
    fun `not triggered when added and condition is false`() {
        triggerStorage.startObserving()

        triggerStorage.add(trigger(action = action, condition = "@{false}"))

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `triggered when condition changes from false to true`() {
        triggerStorage.startObserving()

        val variable = Variable.BooleanVariable("condition", false)
        variableController.declare(variable)

        triggerStorage.add(trigger(action = action, condition = "@{condition}"))

        assertEquals(emptyList(), actionHandler.handledActions)

        variable.set(true)

        assertTriggered()
    }

    @Test
    fun `not triggered when condition changes from true to false`() {
        triggerStorage.startObserving()

        val variable = Variable.BooleanVariable("condition", true)
        variableController.declare(variable)

        triggerStorage.add(trigger(action = action, condition = "@{condition}"))

        assertTriggered()

        variable.set(false)

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `not triggered when variable changes and mode=on_condition`() {
        triggerStorage.startObserving()

        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        triggerStorage.add(
            trigger(
                action = action,
                condition = "@{counter > 10}",
                mode = Mode.ON_CONDITION
            )
        )

        variable.set(20)

        assertTriggered()

        variable.set(21)

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `triggered when variable changes and mode=on_variable`() {
        triggerStorage.startObserving()

        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        triggerStorage.add(
            trigger(
                action = action,
                condition = "@{counter > 10}",
                mode = Mode.ON_VARIABLE
            )
        )

        variable.set(20)

        assertTriggered()

        variable.set(21)

        assertTriggered()
    }

    @Test
    fun `not triggered when added after stopObserving is called`() {
        triggerStorage.startObserving()
        triggerStorage.stopObserving()

        triggerStorage.add(trigger(action = action, condition = "@{true}"))

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `triggered when startObserving is called`() {
        triggerStorage.stopObserving()
        triggerStorage.add(trigger(action = action, condition = "@{true}"))

        assertEquals(emptyList(), actionHandler.handledActions)

        triggerStorage.startObserving()

        assertTriggered()
    }

    @Test
    fun `not triggered when startObserving is called and was triggered before`() {
        triggerStorage.startObserving()

        triggerStorage.add(trigger(action = action, condition = "@{true}"))

        assertTriggered()

        triggerStorage.stopObserving()
        triggerStorage.startObserving()

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `keeps observing while another observer remains`() {
        val variable = Variable.BooleanVariable("condition", false)
        variableController.declare(variable)
        triggerStorage.add(trigger(action = action, condition = "@{condition}"))
        triggerStorage.startObserving()
        triggerStorage.startObserving()

        triggerStorage.stopObserving()
        variable.set(true)

        assertTriggered()
    }

    @Test
    fun `stops observing when the last observer stops`() {
        val variable = Variable.BooleanVariable("condition", false)
        variableController.declare(variable)
        triggerStorage.add(trigger(action = action, condition = "@{condition}"))
        triggerStorage.startObserving()
        triggerStorage.startObserving()

        triggerStorage.stopObserving()
        triggerStorage.stopObserving()
        variable.set(true)

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `clearObservers stops observing for every observer`() {
        val variable = Variable.BooleanVariable("condition", false)
        variableController.declare(variable)
        triggerStorage.add(trigger(action = action, condition = "@{condition}"))
        triggerStorage.startObserving()
        triggerStorage.startObserving()

        triggerStorage.clearObservers()
        variable.set(true)

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `late stopObserving after clearObservers does not block the next observer`() {
        triggerStorage.startObserving()
        triggerStorage.clearObservers()
        triggerStorage.stopObserving()

        triggerStorage.startObserving()
        triggerStorage.add(trigger(action = action, condition = "@{true}"))

        assertTriggered()
    }

    @Test
    fun `triggered when variable changes after mode switches to on_variable`() {
        triggerStorage.startObserving()
        val mode = Variable.StringVariable("mode", "on_condition")
        val value = Variable.IntegerVariable("value", 1)
        variableController.declare(mode, value)
        triggerStorage.add(
            trigger(
                action = action,
                condition = "@{value > 0}",
                mode = triggerModeExpression("@{mode}"),
            )
        )
        assertTriggered()

        mode.set("on_variable")
        assertEquals(emptyList(), actionHandler.handledActions)
        value.set(2)

        assertTriggered()
    }

    @Test
    fun `not triggered when variable changes after mode switches to on_condition`() {
        triggerStorage.startObserving()
        val mode = Variable.StringVariable("mode", "on_variable")
        val value = Variable.IntegerVariable("value", 1)
        variableController.declare(mode, value)
        triggerStorage.add(
            trigger(
                action = action,
                condition = "@{value > 0}",
                mode = triggerModeExpression("@{mode}"),
            )
        )
        assertTriggered()

        mode.set("on_condition")
        value.set(2)

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `keeps on_variable mode after mode variable is removed`() {
        reporter.failOnError = false
        triggerStorage.startObserving()
        val mode = Variable.StringVariable("mode", "on_variable")
        val value = Variable.IntegerVariable("value", 0)
        variableController.declare(mode, value)
        triggerStorage.add(
            trigger(
                action = action,
                condition = "@{value > 0}",
                mode = triggerModeExpression("@{mode}", failOnError = false),
            )
        )

        variableController.removeAll("mode")
        value.set(1)
        assertTriggered()
        value.set(2)

        assertTriggered()
    }

    private fun assertTriggered() {
        val handled = actionHandler.handledAction
        assertEquals(DivActionSource.TRIGGER, handled.source)
        assertEquals("test-action", handled.url.toString())
        actionHandler.reset()
    }
}

private val action = action(url = "test-action")
