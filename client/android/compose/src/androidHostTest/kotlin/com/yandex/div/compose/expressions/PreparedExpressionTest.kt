package com.yandex.div.compose.expressions

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.async.PreparedExpression
import com.yandex.div.compose.async.PreparedExpressionPlan
import com.yandex.div.compose.createExpressionResolver
import com.yandex.div.compose.rootVariableProvider
import com.yandex.div.compose.variables.VariableAndConstantProvider
import com.yandex.div.core.json.JsonObject
import com.yandex.div.evaluable.EvaluableType
import com.yandex.div.evaluable.EvaluationContext
import com.yandex.div.evaluable.ExpressionContext
import com.yandex.div.evaluable.Function
import com.yandex.div.evaluable.FunctionArgument
import com.yandex.div.evaluable.FunctionProvider
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.colorExpression
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.intExpression
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.Locale
import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import com.yandex.div.core.type.Color as DivColor

@RunWith(AndroidJUnit4::class)
class PreparedExpressionTest {
    private val controller = DivVariableController()
    private val resolver = createExpressionResolver(variableController = controller)

    @Test
    fun `prepared value is consumed and later variable updates still notify`() {
        val variable = Variable.IntegerVariable("counter", 7)
        controller.declare(variable)
        val plan = assertNotNull(PreparedExpressionPlan.create("@{counter * 2}"))
        val snapshot = assertNotNull(plan.snapshot(resolver.expressionPreparationInput))
        val prepared = PreparedExpression(plan.rawExpression, 15L, snapshot)
        assertEquals(1, resolver.installPrepared(prepared))

        val ref = ExpressionCache(AndroidExpressionCacheResolver(resolver))
            .getOrCreate(intExpression("@{counter * 2}"), Long::class)
        ref.onRemembered()
        assertEquals(15L, ref.value)
        variable.set(9)
        assertEquals(18L, ref.value)
        ref.onForgotten()
    }

    @Test
    fun `changed snapshot is rejected before publication`() {
        val variable = Variable.IntegerVariable("counter", 7)
        controller.declare(variable)
        val plan = assertNotNull(PreparedExpressionPlan.create("@{counter * 2}"))
        val prepared = assertNotNull(plan.evaluate(assertNotNull(plan.snapshot(resolver.expressionPreparationInput))))
        variable.set(10)
        assertEquals(0, resolver.installPrepared(prepared))
        assertEquals(20L, intExpression("@{counter * 2}").evaluate(resolver))
    }

    @Test
    fun `changed value after publication is checked again before use`() {
        val variable = Variable.IntegerVariable("counter", 7)
        controller.declare(variable)
        val plan = assertNotNull(PreparedExpressionPlan.create("@{counter * 2}"))
        val prepared = assertNotNull(plan.evaluate(assertNotNull(plan.snapshot(resolver.expressionPreparationInput))))
        assertEquals(1, resolver.installPrepared(prepared))
        variable.set(11)
        assertEquals(22L, intExpression("@{counter * 2}").evaluate(resolver))
    }

    @Test
    fun `a variable replaced by a property bypasses its prepared value`() {
        val provider = mock<VariableAndConstantProvider>()
        controller.declare(Variable.IntegerVariable("counter", 7))
        whenever(provider.controller).thenReturn(controller)
        whenever(provider.constants).thenReturn(rootVariableProvider(controller).constants)
        whenever(provider.get("counter")).thenReturn(7L)
        val propertyResolver = createExpressionResolver(variableProvider = provider)
        val plan = assertNotNull(PreparedExpressionPlan.create("@{counter * 2}"))
        val prepared = assertNotNull(plan.evaluate(assertNotNull(plan.snapshot(propertyResolver.expressionPreparationInput))))
        assertEquals(1, propertyResolver.installPrepared(prepared))

        whenever(provider.getVariable("counter")).thenReturn(mock<Variable.PropertyVariable>())

        assertNull(propertyResolver.findPreparedExpression("@{counter * 2}"))
        assertEquals(14L, intExpression("@{counter * 2}").evaluate(propertyResolver))
    }

    @Test
    fun `clearing the scope rejects pending prepared values`() {
        val raw = "@{'prepared'}"
        val plan = assertNotNull(PreparedExpressionPlan.create(raw))
        val generation = resolver.expressionPreparationGeneration
        val prepared = assertNotNull(plan.evaluate(emptyMap()))
        resolver.close()

        assertEquals(0, resolver.installPreparedExpressions(generation, listOf(prepared)))
        assertFailsWith<IllegalStateException> { expression(raw).evaluate(resolver) }
    }

    @Test
    fun `prepared raw result preserves per-property conversion`() {
        val raw = "@{'#ff000000'}"
        val prepared = PreparedExpression(raw, "#ffaabbcc", emptyMap())
        resolver.installPrepared(prepared)
        assertEquals(DivColor.create(0xFFAABBCC.toInt()), colorExpression(raw).evaluate(resolver))
        assertEquals("#ffaabbcc", expression(raw).evaluate(resolver))
    }

    @Test
    fun `impure function is rejected without invocation`() {
        var invoked = false
        val function = object : Function() {
            override val name = "side_effect"
            override val declaredArgs = emptyList<FunctionArgument>()
            override val resultType = EvaluableType.INTEGER
            override val isPure = false
            override fun evaluate(
                evaluationContext: EvaluationContext,
                expressionContext: ExpressionContext,
                args: List<Any>,
            ): Any {
                invoked = true
                return 1L
            }
        }
        val provider = object : FunctionProvider {
            override fun get(name: String, args: List<EvaluableType>): Function = function
            override fun getMethod(name: String, args: List<EvaluableType>): Function = function
        }
        val plan = assertNotNull(PreparedExpressionPlan.create("@{side_effect()}"))
        assertNull(plan.evaluate(emptyMap(), provider))
        assertFalse(invoked)
    }

    @Test
    fun `local date formatting uses the current timezone after preparation`() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val raw = "@{formatDateAsLocalWithLocale(parseUnixTime(0), 'HH:mm', 'en-US')}"
            val plan = assertNotNull(PreparedExpressionPlan.create(raw))
            plan.evaluate(emptyMap())?.let { resolver.installPrepared(it) }

            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))

            assertEquals("09:00", expression(raw).evaluate(resolver))
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun `number formatting without a locale uses the current locale after preparation`() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ru-RU"))
            val raw = "@{decimalFormat(1234.5, '#,##0.00')}"
            val plan = assertNotNull(PreparedExpressionPlan.create(raw))
            plan.evaluate(emptyMap())?.let { resolver.installPrepared(it) }

            Locale.setDefault(Locale.US)

            assertEquals("1,234.50", expression(raw).evaluate(resolver))
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `fallback from an unsupported stored value read is not prepared`() {
        val plan = assertNotNull(PreparedExpressionPlan.create("@{getStoredStringValue('title', 'empty') !: 'fallback'}"))

        assertNull(plan.evaluate(emptyMap()))
    }

    @Test
    fun `mutable JSON variables are excluded from the snapshot`() {
        controller.declare(Variable.DictVariable("value", JsonObject("{\"key\":1}")))
        val plan = assertNotNull(PreparedExpressionPlan.create("@{value}"))
        assertNull(plan.snapshot(resolver.expressionPreparationInput))
    }

    private fun DivComposeExpressionResolver.installPrepared(expression: PreparedExpression): Int =
        installPreparedExpressions(expressionPreparationGeneration, listOf(expression))
}
