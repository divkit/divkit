package com.yandex.div.compose.expressions

import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.async.PreparedExpression
import com.yandex.div.compose.async.PreparedExpressionPlan
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.createExpressionResolver
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.core.json.JsonObject
import com.yandex.div.evaluable.EvaluableType
import com.yandex.div.evaluable.EvaluationContext
import com.yandex.div.evaluable.ExpressionContext
import com.yandex.div.evaluable.Function
import com.yandex.div.evaluable.FunctionArgument
import com.yandex.div.evaluable.FunctionProvider
import com.yandex.div.model.DivEvaluableType
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.colorExpression
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.property
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import com.yandex.div.core.type.Color as DivColor

class PreparedExpressionTest : ComposeTestBase() {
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

        val ref = ExpressionCache(resolver)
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
        val snapshot = assertNotNull(plan.snapshot(resolver.expressionPreparationInput))
        val prepared = assertNotNull(plan.evaluate(snapshot))
        variable.set(10)
        assertEquals(0, resolver.installPrepared(prepared))
        assertEquals(20L, intExpression("@{counter * 2}").evaluate(resolver))
    }

    @Test
    fun `changed value after publication is checked again before use`() {
        val variable = Variable.IntegerVariable("counter", 7)
        controller.declare(variable)
        val plan = assertNotNull(PreparedExpressionPlan.create("@{counter * 2}"))
        val snapshot = assertNotNull(plan.snapshot(resolver.expressionPreparationInput))
        val prepared = assertNotNull(plan.evaluate(snapshot))
        assertEquals(1, resolver.installPrepared(prepared))
        variable.set(11)
        assertEquals(22L, intExpression("@{counter * 2}").evaluate(resolver))
    }

    @Test
    fun `a variable replaced by a property bypasses its prepared value`() {
        controller.declare(Variable.IntegerVariable("counter", 7))
        val context = createDivContext(divConfiguration {
            reporter = TestReporter()
            variableController = controller
        })
        val root = context.getViewContext(data(text(text = "Card"))).rootLocalComponent
        val cardResolver = root.expressionResolver
        val raw = "@{counter * 2}"
        val plan = assertNotNull(PreparedExpressionPlan.create(raw))
        val snapshot = assertNotNull(plan.snapshot(cardResolver.expressionPreparationInput))
        val prepared = assertNotNull(plan.evaluate(snapshot))
        assertEquals(1, cardResolver.installPrepared(prepared))

        val counter = property("counter", DivEvaluableType.INTEGER, get = "@{7}")
        val variable = assertNotNull(root.variableAdapter.convert(counter))
        root.variableProvider.controller.declare(variable)

        assertNull(cardResolver.findPreparedExpression(raw))
        assertEquals(14L, intExpression(raw).evaluate(cardResolver))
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
    fun `fallback from an unsupported stored value read is not prepared`() {
        val raw = "@{getStoredStringValue('title', 'empty') !: 'fallback'}"
        val plan = assertNotNull(PreparedExpressionPlan.create(raw))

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
