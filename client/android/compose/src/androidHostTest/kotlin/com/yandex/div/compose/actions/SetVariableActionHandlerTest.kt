package com.yandex.div.compose.actions

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.core.json.JsonArray
import com.yandex.div.model.DivAction
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.color
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.typedColorValue
import com.yandex.div.test.model.typedValue
import org.junit.runner.RunWith
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import com.yandex.div.core.type.Color as DivColor

@RunWith(AndroidJUnit4::class)
class SetVariableActionHandlerTest {
    private val actionHandlerEnvironment = ActionHandlerEnvironment()

    private val reporter: TestReporter
        get() = actionHandlerEnvironment.reporter

    private val variableController: DivVariableController
        get() = actionHandlerEnvironment.variableController

    @BeforeTest
    fun setUp() {
        actionHandlerEnvironment.init(
            setVariableActionHandler = SetVariableActionHandler(
                reporter = reporter
            )
        )
    }

    @Test
    fun `set string variable`() {
        val variable = Variable.StringVariable("var", "value")
        variableController.declare(variable)

        handle(
            action(typed = setVariableAction("var", typedValue("new value")))
        )

        assertEquals("new value", variable.getValue())
    }

    @Test
    fun `set integer variable`() {
        val variable = Variable.IntegerVariable("counter", 10)
        variableController.declare(variable)

        handle(
            action(typed = setVariableAction("counter", typedValue(20)))
        )

        assertEquals(20L, variable.getValue())
    }

    @Test
    fun `set color variable`() {
        val variable = Variable.ColorVariable("color", DivColor.create(0xAABBCC))
        variableController.declare(variable)

        handle(
            action(typed = setVariableAction("color", typedColorValue(0xBBCCDDEE)))
        )

        assertEquals(color(0xBBCCDDEE), variable.getValue())
    }

    @Test
    fun `set array variable`() {
        val variable = Variable.ArrayVariable("var", JsonArray {})
        variableController.declare(variable)

        val newValue = JsonArray {
            add("value")
            add(123)
        }
        handle(
            action(typed = setVariableAction("var", typedValue(newValue)))
        )

        assertEquals(newValue, variable.getValue())
    }

    @Test
    fun `invalid integer value`() {
        reporter.failOnError = false

        val variable = Variable.IntegerVariable("var", 123)
        variableController.declare(variable)

        handle(
            action(typed = setVariableAction("var", typedValue("invalid value")))
        )

        assertEquals(123L, variable.getValue())
        assertEquals(
            "Trying to set value with invalid type (string) to variable var",
            reporter.lastError
        )
    }

    @Test
    fun `div-action with string value`() {
        val variable = Variable.StringVariable("var", "value")
        variableController.declare(variable)

        handle(action(url = "div-action://set_variable?name=var&value=new value"))

        assertEquals("new value", variable.getValue())
    }

    @Test
    fun `div-action with boolean value (true)`() {
        val variable = Variable.BooleanVariable("var", false)
        variableController.declare(variable)

        handle(action(url = "div-action://set_variable?name=var&value=true"))

        assertEquals(true, variable.getValue())
    }

    @Test
    fun `div-action with boolean value (1)`() {
        val variable = Variable.BooleanVariable("var", false)
        variableController.declare(variable)

        handle(action(url = "div-action://set_variable?name=var&value=1"))

        assertEquals(true, variable.getValue())
    }

    @Test
    fun `div-action with invalid boolean value`() {
        reporter.failOnError = false

        val variable = Variable.BooleanVariable("var", false)
        variableController.declare(variable)

        handle(action(url = "div-action://set_variable?name=var&value=3"))

        assertEquals(false, variable.getValue())
        assertEquals("Failed to convert value to Boolean: 3", reporter.lastError)
    }

    @Test
    fun `div-action with double value`() {
        val variable = Variable.DoubleVariable("counter", 12.3)
        variableController.declare(variable)

        handle(action(url = "div-action://set_variable?name=counter&value=123.45"))

        assertEquals(123.45, variable.getValue())
    }

    @Test
    fun `div-action with color value`() {
        val variable = Variable.ColorVariable("color", DivColor.create(0xAABBCC))
        variableController.declare(variable)

        handle(action(url = "div-action://set_variable?name=color&value=%23BBCCDDEE"))

        assertEquals(color(0xBBCCDDEE), variable.getValue())
    }

    @Test
    fun `div-action with invalid color value`() {
        reporter.failOnError = false

        val variable = Variable.ColorVariable("color", DivColor.create(0xAABBCC))
        variableController.declare(variable)

        handle(action(url = "div-action://set_variable?name=color&value=invalid"))

        assertEquals(color(0xAABBCC), variable.getValue())
        assertEquals("Failed to parse Color: invalid", reporter.lastError)
    }

    @Test
    fun `div-action with invalid integer value`() {
        reporter.failOnError = false

        val variable = Variable.IntegerVariable("var", 123)
        variableController.declare(variable)

        handle(action(url = "div-action://set_variable?name=var&value=invalid"))

        assertEquals(123L, variable.getValue())
        assertEquals("Failed to convert value to Long: invalid", reporter.lastError)
    }

    private fun handle(action: DivAction) = actionHandlerEnvironment.handle(action)
}
