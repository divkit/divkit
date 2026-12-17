package com.yandex.div.compose.expressions

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.createExpressionResolver
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.colorExpression
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.intExpression
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.spy
import org.mockito.kotlin.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import com.yandex.div.core.type.Color as DivColor

@RunWith(AndroidJUnit4::class)
class ExpressionCacheTest {
    private val variableController = DivVariableController()

    private val expressionResolver = createExpressionResolver(
        variableController = variableController
    )

    private val resolver = spy(AndroidExpressionCacheResolver(expressionResolver))
    private val cache = ExpressionCache(resolver)

    private inline fun <reified T : Any> ExpressionCache.getOrCreate(
        expression: Expression<T>,
    ): ExpressionCacheRef<T> = getOrCreate(expression, T::class)

    @Test
    fun `getOrCreate() returns ref with initial variable value`() {
        variableController.declare(Variable.IntegerVariable("counter", 7))

        val ref = cache.getOrCreate(intExpression("@{counter}"))

        assertEquals(7L, ref.value)
    }

    @Test
    fun `getOrCreate() calls evaluate() only once for two expressions with the same raw string`() {
        val expression1 = expression("@{'test'}")
        val ref1 = cache.getOrCreate(expression1)
        ref1.onRemembered()

        val expression2 = expression("@{'test'}")
        val ref2 = cache.getOrCreate(expression2)
        ref2.onRemembered()

        verify(resolver).evaluate(any<ExpressionCache.Key<String>>())
    }

    @Test
    fun `two pending refs share a subscription after onRemembered()`() {
        val expression = expression("@{'test'}")
        val ref1 = cache.getOrCreate(expression)
        val ref2 = cache.getOrCreate(expression)

        ref1.onRemembered()
        ref2.onRemembered()

        verify(resolver).observe(any<ExpressionCache.Key<String>>(), any())
    }

    @Test
    fun `getOrCreate() keeps separate values for the same raw string with different types`() {
        val rawExpression = "@{'#ffaabbcc'}"

        val colorRef = cache.getOrCreate(colorExpression(rawExpression))
        val stringRef = cache.getOrCreate(expression(rawExpression))

        assertEquals(DivColor.create(0xFFAABBCC.toInt()), colorRef.value)
        assertEquals("#ffaabbcc", stringRef.value)
    }

    @Test
    fun `two refs created before either is remembered still share one entry`() {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val ref1 = cache.getOrCreate(intExpression("@{counter}"))
        val ref2 = cache.getOrCreate(intExpression("@{counter}"))

        ref1.onRemembered()
        ref2.onRemembered()

        variable.set(99)

        assertEquals(99L, ref1.value)
        assertEquals(99L, ref2.value)

        ref1.onForgotten()

        variable.set(100)

        assertEquals(100L, ref2.value)
    }

    @Test
    fun `state updates when variable changes after onRemembered()`() {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val ref = cache.getOrCreate(intExpression("@{counter}"))
        ref.onRemembered()
        variable.set(99)

        assertEquals(99L, ref.value)
    }

    @Test
    fun `state updates when variable changes before onRemembered()`() {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val ref = cache.getOrCreate(intExpression("@{counter}"))
        variable.set(99)

        assertEquals(99L, ref.value)
    }

    @Test
    fun `onAbandoned() removes unretained entry`() {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val abandonedRef = cache.getOrCreate(intExpression("@{counter}"))
        abandonedRef.onAbandoned()

        variable.set(99)

        val ref = cache.getOrCreate(intExpression("@{counter}"))

        assertEquals(99L, ref.value)
    }

    @Test
    fun `onAbandoned() closes subscription when last pending ref leaves`() {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val ref = cache.getOrCreate(intExpression("@{counter}"))
        ref.onAbandoned()

        variable.set(99)

        assertEquals(1L, ref.value)
    }

    @Test
    fun `onAbandoned() keeps subscription while another ref is pending`() {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val ref1 = cache.getOrCreate(intExpression("@{counter}"))
        val ref2 = cache.getOrCreate(intExpression("@{counter}"))

        ref1.onAbandoned()

        variable.set(99)

        assertEquals(99L, ref2.value)
    }

    @Test
    fun `onAbandoned() keeps entry while another ref is pending`() {
        val expression = expression("@{'test'}")
        val ref = cache.getOrCreate(expression)
        cache.getOrCreate(expression)

        ref.onAbandoned()
        cache.getOrCreate(expression)

        verify(resolver).evaluate(any<ExpressionCache.Key<String>>())
    }

    @Test
    fun `pending ref keeps subscription between remembered consumers`() {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val ref1 = cache.getOrCreate(intExpression("@{counter}"))
        val ref2 = cache.getOrCreate(intExpression("@{counter}"))
        ref1.onRemembered()
        ref1.onForgotten()

        variable.set(99)
        ref2.onRemembered()

        assertEquals(99L, ref2.value)
    }

    @Test
    fun `onForgotten() closes subscription when last consumer leaves`() {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val ref = cache.getOrCreate(intExpression("@{counter}"))
        ref.onRemembered()
        ref.onForgotten()

        variable.set(99)

        assertEquals(1L, ref.value)
    }

    @Test
    fun `onForgotten() does not close subscription while other consumers remain`() {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val ref1 = cache.getOrCreate(intExpression("@{counter}"))
        val ref2 = cache.getOrCreate(intExpression("@{counter}"))
        ref1.onRemembered()
        ref2.onRemembered()
        ref1.onForgotten()

        variable.set(42)

        assertEquals(42L, ref2.value)
    }

    @Test
    fun `onForgotten() on non-retained ref is a no-op`() {
        val variable = Variable.IntegerVariable("counter", 1)
        variableController.declare(variable)

        val ref = cache.getOrCreate(intExpression("@{counter}"))
        ref.onForgotten()

        variable.set(99)

        assertEquals(99L, ref.value)
    }
}
