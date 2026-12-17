package com.yandex.div.compose.expressions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.RecomposeScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.currentRecomposeScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.mockLocalComponent
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.StringConstantExpression
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.intExpression
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

@RunWith(AndroidJUnit4::class)
class ExpressionUtilsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val reporter = TestReporter()
    private val variableController = DivVariableController()

    private val localComponent = mockLocalComponent(
        reporter = reporter,
        variableController = variableController
    )

    @Test
    fun `observed value changes when variable changes`() {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val expression = intExpression("@{counter}")
        var observedValue by mutableStateOf(0)

        setContent {
            observedValue = expression.observedIntValue()
        }

        assertEquals(1, observedValue)

        variable.set(2)
        composeRule.waitForIdle()

        assertEquals(2, observedValue)
    }

    @Test
    fun `observedValue() with default value yields resolved expression`() {
        val expression = intExpression("@{20}")
        var observedValue by mutableStateOf(0)

        setContent {
            observedValue = expression.observedIntValue(defaultValue = 10)
        }

        assertEquals(20, observedValue)
    }

    @Test
    fun `observed value has default value if expression is null`() {
        val expression: Expression<Int>? = null
        var observedValue by mutableStateOf(0)

        setContent {
            observedValue = expression.observedValue(defaultValue = 10)
        }

        assertEquals(10, observedValue)
    }

    // TODO: observedValue(defaultValue) must yield the given default value for invalid expression,
    //  but MutableExpression.evaluate() returns type default value for invalid expressions.
    @Test
    fun `observedValue() with default value yields type default value if expression is invalid`() {
        reporter.failOnError = false

        val expression = intExpression("@{invalid_expression}", failOnError = false)
        var observedValue by mutableStateOf(-1)

        setContent {
            observedValue = expression.observedIntValue(defaultValue = 10)
        }

        assertEquals(0, observedValue)
    }

    @Test
    fun `observed value does not change when it leaves composition`() {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val expression = intExpression("@{counter}")
        var showExpression by mutableStateOf(true)
        var observedValue by mutableStateOf(0)

        setContent {
            if (showExpression) {
                observedValue = expression.observedIntValue()
            }
        }

        assertEquals(1, observedValue)

        showExpression = false
        variable.set(2)
        composeRule.waitForIdle()

        assertEquals(1, observedValue)
    }

    @Test
    fun `observed value resolves constant`() {
        val expression = Expression.constant("Hello, world!")
        var observedValue by mutableStateOf("")

        setContent {
            observedValue = expression.observedValue()
        }

        assertEquals("Hello, world!", observedValue)
    }

    @Test
    fun `observed value resolves constant with slashes`() {
        val expression = StringConstantExpression("Hello, world! \\\\")
        var observedValue by mutableStateOf("")

        setContent {
            observedValue = expression.observedValue()
        }

        assertEquals("Hello, world! \\", observedValue)
    }

    @Test
    fun `observedValue() with transform yields transformed value`() {
        val counter = Variable.IntegerVariable("counter", 1)
        variableController.declare(counter)

        val expression = intExpression("@{counter}")
        var observedValue by mutableStateOf("")

        setContent {
            observedValue = expression.observedValue(transform = { "counter = $it" })
        }

        assertEquals("counter = 1", observedValue)

        counter.set(2)
        composeRule.waitForIdle()

        assertEquals("counter = 2", observedValue)
    }

    @Test
    fun `transformed value is reused when composition is invalidated`() {
        variableController.declare(Variable.IntegerVariable("counter", 1))
        val expression = intExpression("@{counter}")
        var observedValue: ByteArray? = null
        lateinit var scope: RecomposeScope

        setContent {
            scope = currentRecomposeScope
            observedValue = expression.observedValue { byteArrayOf(it.toByte()) }
        }
        val initialValue = observedValue

        composeRule.runOnIdle { scope.invalidate() }
        composeRule.waitForIdle()

        assertSame(initialValue, observedValue)
    }

    @Test
    fun `observed value changes when expression instance changes`() {
        val counterA = Variable.IntegerVariable("counter_a", 1)
        variableController.declare(counterA)

        val counterB = Variable.IntegerVariable("counter_b", 10)
        variableController.declare(counterB)

        val expressionA = intExpression("@{counter_a}")
        val expressionB = intExpression("@{counter_b}")
        var useExpressionB by mutableStateOf(false)
        var observedValue by mutableLongStateOf(0L)

        setContent {
            val expression = if (useExpressionB) expressionB else expressionA
            observedValue = expression.observedValue()
        }

        assertEquals(1L, observedValue)

        useExpressionB = true
        composeRule.waitForIdle()

        assertEquals(10L, observedValue)

        counterA.set(2)
        counterB.set(20)
        composeRule.waitForIdle()

        assertEquals(20L, observedValue)
    }

    @Test
    fun `recompose once when variable changes`() {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val expression = intExpression("@{counter}")
        var recompositionCount = 0
        var observedValue1 by mutableLongStateOf(0L)
        var observedValue2 by mutableLongStateOf(0L)

        setContent {
            observedValue1 = expression.observedValue()
            observedValue2 = expression.observedValue()
            SideEffect { recompositionCount++ }
        }

        assertEquals(1, recompositionCount)
        assertEquals(1L, observedValue1)
        assertEquals(1L, observedValue2)

        variable.set(20)
        composeRule.waitForIdle()

        assertEquals(2, recompositionCount)
        assertEquals(20L, observedValue1)
        assertEquals(20L, observedValue2)
    }

    @Test
    fun `recompose once when multiple variables change`() {
        val variable1 = Variable.IntegerVariable("counter1", 1)
        val variable2 = Variable.IntegerVariable("counter2", 1)
        variableController.declare(variable1, variable2)

        val expression1 = intExpression("@{counter1}")
        val expression2 = intExpression("@{counter2}")
        var recompositionCount = 0
        var observedValue1 by mutableLongStateOf(0L)
        var observedValue2 by mutableLongStateOf(0L)

        setContent {
            observedValue1 = expression1.observedValue()
            observedValue2 = expression2.observedValue()
            SideEffect { recompositionCount++ }
        }

        assertEquals(1, recompositionCount)
        assertEquals(1L, observedValue1)
        assertEquals(1L, observedValue2)

        variable1.set(20)
        variable2.set(30)
        composeRule.waitForIdle()

        assertEquals(2, recompositionCount)
        assertEquals(20L, observedValue1)
        assertEquals(30L, observedValue2)
    }

    private fun setContent(content: @Composable () -> Unit) {
        composeRule.setContent {
            CompositionLocalProvider(LocalComponent provides localComponent) {
                content()
            }
        }
    }
}
