package com.yandex.div.compose.expressions

import androidx.compose.runtime.RecomposeScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.currentRecomposeScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.LocalComponentTestBase
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.StringConstantExpression
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.intExpression
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

@OptIn(ExperimentalTestApi::class)
class ExpressionUtilsTest : LocalComponentTestBase() {
    @Test
    fun `observed value changes when variable changes`() = runComposeUiTest {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val expression = intExpression("@{counter}")
        var observedValue by mutableStateOf(0)

        setContentWithLocalComponent {
            observedValue = expression.observedIntValue()
        }

        assertEquals(1, observedValue)

        variable.set(2)
        waitForIdle()

        assertEquals(2, observedValue)
    }

    @Test
    fun `observedValue with default value yields resolved expression`() = runComposeUiTest {
        val expression = intExpression("@{20}")
        var observedValue by mutableStateOf(0)

        setContentWithLocalComponent {
            observedValue = expression.observedIntValue(defaultValue = 10)
        }

        assertEquals(20, observedValue)
    }

    @Test
    fun `observed value has default value if expression is null`() = runComposeUiTest {
        val expression: Expression<Int>? = null
        var observedValue by mutableStateOf(0)

        setContentWithLocalComponent {
            observedValue = expression.observedValue(defaultValue = 10)
        }

        assertEquals(10, observedValue)
    }

    // TODO: observedValue(defaultValue) must yield the given default value for invalid expression,
    //  but MutableExpression.evaluate() returns type default value for invalid expressions.
    @Test
    fun `observedValue with default value yields type default value if expression is invalid`() = runComposeUiTest {
        reporter.failOnError = false

        val expression = intExpression("@{invalid_expression}", failOnError = false)
        var observedValue by mutableStateOf(-1)

        setContentWithLocalComponent {
            observedValue = expression.observedIntValue(defaultValue = 10)
        }

        assertEquals(0, observedValue)
    }

    @Test
    fun `observed value does not change when it leaves composition`() = runComposeUiTest {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val expression = intExpression("@{counter}")
        var showExpression by mutableStateOf(true)
        var observedValue by mutableStateOf(0)

        setContentWithLocalComponent {
            if (showExpression) {
                observedValue = expression.observedIntValue()
            }
        }

        assertEquals(1, observedValue)

        showExpression = false
        variable.set(2)
        waitForIdle()

        assertEquals(1, observedValue)
    }

    @Test
    fun `observed value resolves constant`() = runComposeUiTest {
        val expression = Expression.constant("Hello, world!")
        var observedValue by mutableStateOf("")

        setContentWithLocalComponent {
            observedValue = expression.observedValue()
        }

        assertEquals("Hello, world!", observedValue)
    }

    @Test
    fun `observed value resolves constant with slashes`() = runComposeUiTest {
        val expression = StringConstantExpression("Hello, world! \\\\")
        var observedValue by mutableStateOf("")

        setContentWithLocalComponent {
            observedValue = expression.observedValue()
        }

        assertEquals("Hello, world! \\", observedValue)
    }

    @Test
    fun `observedValue with transform yields transformed value`() = runComposeUiTest {
        val counter = Variable.IntegerVariable("counter", 1)
        variableController.declare(counter)

        val expression = intExpression("@{counter}")
        var observedValue by mutableStateOf("")

        setContentWithLocalComponent {
            observedValue = expression.observedValue(transform = { "counter = $it" })
        }

        assertEquals("counter = 1", observedValue)

        counter.set(2)
        waitForIdle()

        assertEquals("counter = 2", observedValue)
    }

    @Test
    fun `transformed value is reused when composition is invalidated`() = runComposeUiTest {
        variableController.declare(Variable.IntegerVariable("counter", 1))
        val expression = intExpression("@{counter}")
        var observedValue: ByteArray? = null
        lateinit var scope: RecomposeScope

        setContentWithLocalComponent {
            scope = currentRecomposeScope
            observedValue = expression.observedValue { byteArrayOf(it.toByte()) }
        }
        val initialValue = observedValue

        runOnIdle { scope.invalidate() }
        waitForIdle()

        assertSame(initialValue, observedValue)
    }

    @Test
    fun `observed value changes when expression instance changes`() = runComposeUiTest {
        val counterA = Variable.IntegerVariable("counter_a", 1)
        variableController.declare(counterA)

        val counterB = Variable.IntegerVariable("counter_b", 10)
        variableController.declare(counterB)

        val expressionA = intExpression("@{counter_a}")
        val expressionB = intExpression("@{counter_b}")
        var useExpressionB by mutableStateOf(false)
        var observedValue by mutableLongStateOf(0L)

        setContentWithLocalComponent {
            val expression = if (useExpressionB) expressionB else expressionA
            observedValue = expression.observedValue()
        }

        assertEquals(1L, observedValue)

        useExpressionB = true
        waitForIdle()

        assertEquals(10L, observedValue)

        counterA.set(2)
        counterB.set(20)
        waitForIdle()

        assertEquals(20L, observedValue)
    }

    @Test
    fun `recompose once when variable changes`() = runComposeUiTest {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val expression = intExpression("@{counter}")
        var recompositionCount = 0
        var observedValue1 by mutableLongStateOf(0L)
        var observedValue2 by mutableLongStateOf(0L)

        setContentWithLocalComponent {
            observedValue1 = expression.observedValue()
            observedValue2 = expression.observedValue()
            SideEffect { recompositionCount++ }
        }

        assertEquals(1, recompositionCount)
        assertEquals(1L, observedValue1)
        assertEquals(1L, observedValue2)

        variable.set(20)
        waitForIdle()

        assertEquals(2, recompositionCount)
        assertEquals(20L, observedValue1)
        assertEquals(20L, observedValue2)
    }

    @Test
    fun `recompose once when multiple variables change`() = runComposeUiTest {
        val variable1 = Variable.IntegerVariable("counter1", 1)
        val variable2 = Variable.IntegerVariable("counter2", 1)
        variableController.declare(variable1, variable2)

        val expression1 = intExpression("@{counter1}")
        val expression2 = intExpression("@{counter2}")
        var recompositionCount = 0
        var observedValue1 by mutableLongStateOf(0L)
        var observedValue2 by mutableLongStateOf(0L)

        setContentWithLocalComponent {
            observedValue1 = expression1.observedValue()
            observedValue2 = expression2.observedValue()
            SideEffect { recompositionCount++ }
        }

        assertEquals(1, recompositionCount)
        assertEquals(1L, observedValue1)
        assertEquals(1L, observedValue2)

        variable1.set(20)
        variable2.set(30)
        waitForIdle()

        assertEquals(2, recompositionCount)
        assertEquals(20L, observedValue1)
        assertEquals(30L, observedValue2)
    }
}
