package com.yandex.div.compose.variables

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.LocalComponentTestBase
import com.yandex.div.runtime.variable.Variable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class DivVariableMutableStateTest : LocalComponentTestBase() {
    @Test
    fun `string state has initial variable value`() = runComposeUiTest {
        variableController.declare(Variable.StringVariable("input", "hello"))
        var state: MutableState<String>? = null

        setContentWithLocalComponent {
            state = mutableStateFromStringVariable("input")
        }

        assertEquals("hello", state?.value)
    }

    @Test
    fun `string state is null when variable not found`() = runComposeUiTest {
        reporter.failOnError = false
        var state: MutableState<String>? = null

        setContentWithLocalComponent {
            state = mutableStateFromStringVariable("nonexistent")
        }

        assertNull(state)
    }

    @Test
    fun `string state reports error when variable not found`() = runComposeUiTest {
        reporter.failOnError = false

        setContentWithLocalComponent {
            mutableStateFromStringVariable("missing_var")
        }

        assertEquals("Variable 'missing_var' is missing.", reporter.lastError)
    }

    @Test
    fun `string state follows variable declared later`() = runComposeUiTest {
        reporter.failOnError = false
        var state: MutableState<String>? = null
        setContentWithLocalComponent {
            state = mutableStateFromStringVariable("input")
        }

        variableController.declare(Variable.StringVariable("input", "declared"))
        waitForIdle()

        assertEquals("declared", state?.value)
    }

    @Test
    fun `string state reports missing variable once when it is declared later`() = runComposeUiTest {
        reporter.failOnError = false
        setContentWithLocalComponent {
            mutableStateFromStringVariable("input")
        }

        variableController.declare(Variable.StringVariable("input", "declared"))
        waitForIdle()

        assertEquals(listOf("Variable 'input' is missing."), reporter.errors)
    }

    @Test
    fun `string state follows variable declared during its first composition`() = runComposeUiTest {
        reporter.failOnError = false
        var state: MutableState<String>? = null
        setContentWithLocalComponent {
            state = mutableStateFromStringVariable("input")
            if (variableController.get("input") == null) {
                variableController.declare(Variable.StringVariable("input", "declared"))
            }
        }

        assertEquals("declared", state?.value)
    }

    @Test
    fun `string state follows variable declared again after removal`() = runComposeUiTest {
        reporter.failOnError = false
        var state: MutableState<String>? = null
        setContentWithLocalComponent {
            state = mutableStateFromStringVariable("input")
        }
        variableController.declare(Variable.StringVariable("input", "first"))
        waitForIdle()

        variableController.removeAll("input")
        val declaredAgain = Variable.StringVariable("input", "second")
        variableController.declare(declaredAgain)
        waitForIdle()

        assertEquals("second", state?.value)
        state?.value = "written"
        assertEquals("written", declaredAgain.getValue())
    }

    @Test
    fun `string state is null for non-string variable`() = runComposeUiTest {
        reporter.failOnError = false
        variableController.declare(Variable.IntegerVariable("count", 42))
        var state: MutableState<String>? = null

        setContentWithLocalComponent {
            state = mutableStateFromStringVariable("count")
        }

        assertNull(state)
    }

    @Test
    fun `string state reports error for non-string variable`() = runComposeUiTest {
        reporter.failOnError = false
        variableController.declare(Variable.BooleanVariable("flag", true))

        setContentWithLocalComponent {
            mutableStateFromStringVariable("flag")
        }

        assertEquals("variable [flag] is not a string variable", reporter.lastError)
    }

    @Test
    fun `string state does not report error when variable exists`() = runComposeUiTest {
        variableController.declare(Variable.StringVariable("input", "value"))

        setContentWithLocalComponent {
            mutableStateFromStringVariable("input")
        }

        assertNull(reporter.lastError)
    }

    @Test
    fun `string state assignment updates state and variable`() = runComposeUiTest {
        val variable = Variable.StringVariable("input", "initial")
        variableController.declare(variable)
        var state: MutableState<String>? = null

        setContentWithLocalComponent {
            state = mutableStateFromStringVariable("input")
        }

        state?.let { it.value = "updated" }
        waitForIdle()

        assertEquals("updated", state?.value)
        assertEquals("updated", variable.getValue())
    }

    @Test
    fun `string state updates on variable change`() = runComposeUiTest {
        val variable = Variable.StringVariable("input", "first")
        variableController.declare(variable)
        var state: MutableState<String>? = null

        setContentWithLocalComponent {
            state = mutableStateFromStringVariable("input")
        }

        variable.set("second")
        waitForIdle()

        assertEquals("second", state?.value)
    }

    @Test
    fun `string state same value does not trigger recomposition`() = runComposeUiTest {
        val variable = Variable.StringVariable("input", "same")
        variableController.declare(variable)
        var recomposeCount = 0

        setContentWithLocalComponent {
            mutableStateFromStringVariable("input")
            recomposeCount++
        }

        val countAfterInit = recomposeCount

        variable.set("same")
        waitForIdle()

        assertEquals(countAfterInit, recomposeCount)
    }

    @Test
    fun `string state stops observing when leaving composition`() = runComposeUiTest {
        val variable = Variable.StringVariable("input", "initial")
        variableController.declare(variable)
        var show by mutableStateOf(true)
        var state: MutableState<String>? = null

        setContentWithLocalComponent {
            if (show) {
                state = mutableStateFromStringVariable("input")
            }
        }

        assertEquals("initial", state?.value)

        show = false
        waitForIdle()

        variable.set("after_dispose")
        waitForIdle()

        assertEquals("initial", state?.value)
    }

    @Test
    fun `boolean state has initial variable value`() = runComposeUiTest {
        variableController.declare(Variable.BooleanVariable("flag", true))
        var state: MutableState<Boolean>? = null

        setContentWithLocalComponent {
            state = mutableStateFromBooleanVariable("flag")
        }

        assertEquals(true, state?.value)
    }

    @Test
    fun `boolean state has false initial value`() = runComposeUiTest {
        variableController.declare(Variable.BooleanVariable("flag", false))
        var state: MutableState<Boolean>? = null

        setContentWithLocalComponent {
            state = mutableStateFromBooleanVariable("flag")
        }

        assertEquals(false, state?.value)
    }

    @Test
    fun `boolean state is null when variable not found`() = runComposeUiTest {
        reporter.failOnError = false
        var state: MutableState<Boolean>? = null

        setContentWithLocalComponent {
            state = mutableStateFromBooleanVariable("nonexistent")
        }

        assertNull(state)
    }

    @Test
    fun `boolean state assignment updates variable`() = runComposeUiTest {
        val variable = Variable.BooleanVariable("flag", false)
        variableController.declare(variable)
        var state: MutableState<Boolean>? = null

        setContentWithLocalComponent {
            state = mutableStateFromBooleanVariable("flag")
        }

        state?.let { it.value = true }
        waitForIdle()

        assertEquals(true, variable.getValue())
        assertEquals(true, state?.value)
    }

    @Test
    fun `boolean state updates on external change`() = runComposeUiTest {
        val variable = Variable.BooleanVariable("flag", false)
        variableController.declare(variable)
        var state: MutableState<Boolean>? = null

        setContentWithLocalComponent {
            state = mutableStateFromBooleanVariable("flag")
        }

        variable.set(true)
        waitForIdle()

        assertEquals(true, state?.value)
    }

    @Test
    fun `boolean state reports error for non-boolean variable`() = runComposeUiTest {
        reporter.failOnError = false
        variableController.declare(Variable.StringVariable("flag", "flag"))

        setContentWithLocalComponent {
            mutableStateFromBooleanVariable("flag")
        }

        assertEquals("variable [flag] is not a boolean variable", reporter.lastError)
    }

    @Test
    fun `string state is null for boolean variable`() = runComposeUiTest {
        reporter.failOnError = false
        variableController.declare(Variable.BooleanVariable("flag", true))
        var state: MutableState<String>? = null

        setContentWithLocalComponent {
            state = mutableStateFromStringVariable("flag")
        }

        assertNull(state)
        assertEquals("variable [flag] is not a string variable", reporter.lastError)
    }

    @Test
    fun `string state default`() = runComposeUiTest {
        reporter.failOnError = false
        var state: MutableState<String>? = null

        setContentWithLocalComponent {
            state = mutableStateFromVariable("flag", "default")
        }

        assertEquals("default", state?.value)
        assertEquals("Variable 'flag' is missing.", reporter.lastError)
    }

    @Test
    fun `boolean state default`() = runComposeUiTest {
        reporter.failOnError = false
        var state: MutableState<Boolean>? = null

        setContentWithLocalComponent {
            state = mutableStateFromVariable("flag", true)
        }

        assertEquals(true, state?.value)
        assertEquals("Variable 'flag' is missing.", reporter.lastError)
    }
}
