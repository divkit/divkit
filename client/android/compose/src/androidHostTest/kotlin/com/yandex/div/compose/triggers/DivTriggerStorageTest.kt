package com.yandex.div.compose.triggers

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actions.DivActionHandler
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.createExpressionResolver
import com.yandex.div.model.DivTrigger.Mode
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.trigger
import com.yandex.div.test.model.triggerModeExpression
import org.junit.runner.RunWith
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import kotlin.test.Test

@RunWith(AndroidJUnit4::class)
class DivTriggerStorageTest {

    private val actionHandler = mock<DivActionHandler>()
    private val actionHandlingContext = mock<DivActionHandlingContext>()
    private val reporter = TestReporter()
    private val variableController = DivVariableController()

    private val triggerStorage = DivTriggerStorage(
        actionHandler = actionHandler,
        actionHandlingContext = actionHandlingContext,
        expressionResolver = createExpressionResolver(
            reporter = reporter,
            variableController = variableController
        )
    )

    @Test
    fun `not triggered before startObserving is called`() {
        triggerStorage.add(trigger(action = action, condition = "@{true}"))

        verifyNoInteractions(actionHandler)
    }

    @Test
    fun `triggered when added and condition is true`() {
        triggerStorage.startObserving()

        triggerStorage.add(trigger(action = action, condition = "@{true}"))

        verifyTriggered()
    }

    @Test
    fun `not triggered when added and condition is false`() {
        triggerStorage.startObserving()

        triggerStorage.add(trigger(action = action, condition = "@{false}"))

        verifyNoInteractions(actionHandler)
    }

    @Test
    fun `triggered when condition changes from false to true`() {
        triggerStorage.startObserving()

        val variable = Variable.BooleanVariable("condition", false)
        variableController.declare(variable)

        triggerStorage.add(trigger(action = action, condition = "@{condition}"))

        verifyNoInteractions(actionHandler)

        variable.set(true)

        verifyTriggered()
    }

    @Test
    fun `not triggered when condition changes from true to false`() {
        triggerStorage.startObserving()

        val variable = Variable.BooleanVariable("condition", true)
        variableController.declare(variable)

        triggerStorage.add(trigger(action = action, condition = "@{condition}"))

        verifyTriggered()

        variable.set(false)

        verifyNoMoreInteractions(actionHandler)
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

        verifyTriggered()

        variable.set(21)

        verifyNoMoreInteractions(actionHandler)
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

        verifyTriggered()

        variable.set(21)

        verifyTriggered()
    }

    @Test
    fun `not triggered when added after stopObserving() is called`() {
        triggerStorage.startObserving()
        triggerStorage.stopObserving()

        triggerStorage.add(trigger(action = action, condition = "@{true}"))

        verifyNoInteractions(actionHandler)
    }

    @Test
    fun `triggered when startObserving() is called`() {
        triggerStorage.stopObserving()
        triggerStorage.add(trigger(action = action, condition = "@{true}"))

        verifyNoInteractions(actionHandler)

        triggerStorage.startObserving()

        verifyTriggered()
    }

    @Test
    fun `not triggered when startObserving() is called and was triggered before`() {
        triggerStorage.startObserving()

        triggerStorage.add(trigger(action = action, condition = "@{true}"))

        verifyTriggered()

        triggerStorage.stopObserving()
        triggerStorage.startObserving()

        verifyNoInteractions(actionHandler)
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

        verifyTriggered()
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

        verifyNoInteractions(actionHandler)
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

        verifyNoInteractions(actionHandler)
    }

    @Test
    fun `late stopObserving after clearObservers does not block the next observer`() {
        triggerStorage.startObserving()
        triggerStorage.clearObservers()
        triggerStorage.stopObserving()

        triggerStorage.startObserving()
        triggerStorage.add(trigger(action = action, condition = "@{true}"))

        verifyTriggered()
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
        verifyTriggered()

        mode.set("on_variable")
        verifyNoMoreInteractions(actionHandler)
        value.set(2)

        verifyTriggered()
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
        verifyTriggered()

        mode.set("on_condition")
        value.set(2)

        verifyNoMoreInteractions(actionHandler)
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
        verifyTriggered()
        value.set(2)

        verifyTriggered()
    }

    private fun verifyTriggered() {
        verify(actionHandler).handle(actionHandlingContext, listOf(action), DivActionSource.TRIGGER)
        clearInvocations(actionHandler)
    }
}

private val action = action(url = "test-action")
