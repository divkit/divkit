package com.yandex.div.compose.expressions

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createExpressionResolver
import com.yandex.div.compose.rootVariableProvider
import com.yandex.div.compose.variables.DivPropertyVariableExecutor
import com.yandex.div.compose.variables.VariableAndConstantProvider
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Url
import com.yandex.div.evaluable.ScopedStoredValueProvider
import com.yandex.div.model.DivEvaluableType
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.value.TYPE_HELPER_URL
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.expression.observe
import com.yandex.div.runtime.expression.observeWithInitialValue
import com.yandex.div.runtime.variable.DeclarationObserver
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.runtime.variable.VariableSource
import com.yandex.div.runtime.variable.toVariable
import com.yandex.div.test.model.arrayExpression
import com.yandex.div.test.model.dataArray
import com.yandex.div.test.model.dataObject
import com.yandex.div.test.model.dictExpression
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.property
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.spy
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class DivComposeExpressionResolverTest {
    private val storedValueProvider = mock<ScopedStoredValueProvider>()
    private val variableController = DivVariableController()

    private val expressionResolver = createExpressionResolver(
        storedValueProvider = storedValueProvider,
        variableController = variableController
    )

    private val propertyVariableExecutor = DivPropertyVariableExecutor(
        actionHandler = lazy { mock() },
        actionHandlingContext = mock(),
        expressionResolver = expressionResolver
    )

    @Test
    fun `URI converter receives core URL`() {
        val expression = MutableExpression<Any, Url>(
            expressionKey = "url",
            rawExpression = "@{toUrl('https://example.org/')}",
            converter = { it as? Url },
            validator = { true },
            typeHelper = TYPE_HELPER_URL,
        )

        assertEquals(Url.absolute("https://example.org/"), expression.evaluate(expressionResolver))
    }

    @Test
    fun `expression with string function`() {
        assertEquals(
            "length = 9",
            evaluate("length = @{len('123456789')}")
        )
    }

    @Test
    fun `expression with string variables`() {
        variableController.declare(Variable.StringVariable("host", "test.abc"))
        variableController.declare(Variable.StringVariable("path", "path"))

        assertEquals(
            "https://test.abc/path",
            evaluate("https://@{host}/@{path}")
        )
    }

    @Test
    fun `expression with integer variable`() {
        variableController.declare(Variable.IntegerVariable("value", 100))

        assertEquals(
            "value + 10 = 110",
            evaluate("value + 10 = @{value + 10}")
        )
    }

    @Test
    fun `expression with double variable`() {
        variableController.declare(Variable.DoubleVariable("value", 123.45))

        assertEquals(
            "value + 10 = 133.45",
            evaluate("value + 10 = @{value + 10}")
        )
    }

    @Test
    fun `dict expression returns dict variable value`() {
        variableController.declare(Variable.DictVariable("dict", JsonObject("""{"key":"value"}""")))

        val dict = dictExpression("@{dict}").evaluate(expressionResolver)

        assertEquals("""{"key":"value"}""", dict.toString())
    }

    @Test
    fun `array expression returns array built by function`() {
        variableController.declare(Variable.DictVariable("dict", JsonObject("""{"key":"value"}""")))

        val array = arrayExpression("@{getDictKeys(dict)}").evaluate(expressionResolver)

        assertEquals("""["key"]""", array.toString())
    }

    @Test
    fun `dict expression converts external dict with nested containers`() {
        whenever(storedValueProvider.get(name = eq("dict"), scope = any())) doReturn
            dataObject("array" to dataArray(1L, dataObject("key" to "value")))

        val dict = dictExpression("@{getStoredDictValue('dict')}").evaluate(expressionResolver)

        assertEquals("""{"array":[1,{"key":"value"}]}""", dict.toString())
    }

    @Test
    fun `array expression converts fallback array`() {
        variableController.declare(Variable.DictVariable("dict", JsonObject("""{"key":"value"}""")))

        val array = arrayExpression("@{getOptArrayFromDict(dict, 'missing')}").evaluate(expressionResolver)

        assertEquals("[]", array.toString())
    }

    @Test
    fun `expression with property`() {
        variableController.declare(Variable.IntegerVariable("counter", 21))

        val property = property(
            name = "counterX2",
            valueType = DivEvaluableType.INTEGER,
            get = "@{counter * 2}"
        ).toVariable(
            resolver = expressionResolver,
            variableSource = expressionResolver.variableSource,
            propertyVariableExecutor = propertyVariableExecutor,
            logger = { throw it }
        )
        variableController.declare(assertNotNull(property))

        assertEquals("value = 42", evaluate("value = @{counterX2}"))
    }

    @Test
    fun `expression with getStoredStringValue() function`() {
        whenever(storedValueProvider.get(name = eq("value"), scope = any())) doReturn "stored value"

        assertEquals(
            "value = stored value",
            evaluate("value = @{getStoredStringValue('value', 'fallback')}")
        )
    }

    @Test
    fun `evaluate() returns new value when variable changes`() {
        val value = Variable.StringVariable("value", "initial value")
        variableController.declare(value)

        assertEquals("initial value", evaluate("@{value}"))

        value.set("new value")

        assertEquals("new value", evaluate("@{value}"))
    }

    @Test
    fun `observed value changes when variable changes`() {
        val variable = Variable.IntegerVariable("value", 10)
        variableController.declare(variable)

        var value: String? = null
        expression("value = @{value}").observeWithInitialValue(expressionResolver) { value = it }

        assertEquals("value = 10", value)

        variable.set(20)

        assertEquals("value = 20", value)
    }

    @Test
    fun `observed value changes when another observer evaluates a new expression`() {
        val variable = Variable.IntegerVariable("value", 10)
        variableController.declare(variable)
        expression("@{value}").observe(expressionResolver) {
            evaluate("@{value + 1}")
        }
        var value: String? = null
        expression("@{value * 2}").observe(expressionResolver) { value = it }

        variable.set(20)

        assertEquals("40", value)
    }

    @Test
    fun `observed value changes when local variable is declared later`() {
        val reporter = TestReporter().apply { failOnError = false }
        val resolver = createExpressionResolver(
            reporter = reporter,
            variableController = variableController
        )
        val values = mutableListOf<String>()
        expression("@{value}", failOnError = false).observeWithInitialValue(resolver, values::add)
        assertEquals(listOf(""), values)

        val variable = Variable.StringVariable("value", "declared")
        variableController.declare(variable)
        assertEquals(listOf("", "declared"), values)

        variable.set("updated")
        assertEquals(listOf("", "declared", "updated"), values)
    }

    @Test
    fun `observed value changes when parent variable is declared later`() {
        val parentController = DivVariableController()
        val localController = DivVariableController(parentController)
        val reporter = TestReporter().apply { failOnError = false }
        val resolver = createExpressionResolver(
            reporter = reporter,
            variableController = localController
        )
        val values = mutableListOf<String>()
        expression("@{value}", failOnError = false).observeWithInitialValue(resolver, values::add)
        assertEquals(listOf(""), values)

        val variable = Variable.StringVariable("value", "parent")
        parentController.declare(variable)
        variable.set("updated parent")

        assertEquals(listOf("", "parent", "updated parent"), values)
    }

    @Test
    fun `undeclared variable stops notifying and redeclared variable is observed`() {
        val reporter = TestReporter().apply { failOnError = false }
        val resolver = createExpressionResolver(
            reporter = reporter,
            variableController = variableController
        )
        val oldVariable = Variable.StringVariable("value", "old")
        variableController.declare(oldVariable)
        val values = mutableListOf<String>()
        expression("@{value}", failOnError = false).observeWithInitialValue(resolver, values::add)
        assertEquals(listOf("old"), values)

        variableController.removeAll("value")
        assertEquals(listOf("old", "old"), values)

        oldVariable.set("removed")
        assertEquals(listOf("old", "old"), values)

        val newVariable = Variable.StringVariable("value", "new")
        variableController.declare(newVariable)
        newVariable.set("updated")

        assertEquals(listOf("old", "old", "new", "updated"), values)
    }

    @Test
    fun `observed value does not change when subscription is closed`() {
        val variable = Variable.IntegerVariable("value", 10)
        variableController.declare(variable)

        var value: String? = null
        val subscription = expression("value = @{value}")
            .observeWithInitialValue(expressionResolver) { value = it }

        assertEquals("value = 10", value)

        subscription.close()
        variable.set(20)

        assertEquals("value = 10", value)
    }

    @Test
    fun `closed subscription does not observe variable declared later`() {
        val reporter = TestReporter().apply { failOnError = false }
        val resolver = createExpressionResolver(
            reporter = reporter,
            variableController = variableController
        )
        val values = mutableListOf<String>()
        val subscription = expression("@{value}", failOnError = false)
            .observeWithInitialValue(resolver, values::add)
        assertEquals(listOf(""), values)

        subscription.close()
        val variable = Variable.StringVariable("value", "declared")
        variableController.declare(variable)
        variable.set("updated")

        assertEquals(listOf(""), values)
    }

    @Test
    fun `variable observers remain while another subscription is active`() {
        val variable = spy(Variable.IntegerVariable("value", 10))
        val observers = liveObservers(variable)
        variableController.declare(variable)
        val first = expression("@{value}").observe(expressionResolver) {}
        val values = mutableListOf<String>()
        expression("@{value}").observeWithInitialValue(expressionResolver, values::add)
        val activeObservers = observers.toSet()

        first.close()
        variable.set(20)

        assertEquals(activeObservers, observers)
        assertEquals(listOf("10", "20"), values)
    }

    @Test
    fun `variable source observers detach after the last subscription closes`() {
        val variable = spy(Variable.IntegerVariable("value", 10))
        val observers = liveObservers(variable)
        variableController.declare(variable)
        val declarationObservers = mutableListOf<DeclarationObserver>()
        val resolver = createResolver(declarationObservers)
        val subscription = expression("@{value}").observe(resolver) {}
        assertTrue(observers.isNotEmpty())
        assertTrue(declarationObservers.isNotEmpty())

        subscription.close()

        assertTrue(observers.isEmpty())
        assertTrue(declarationObservers.isEmpty())
    }

    @Test
    fun `a new subscription receives updates after the last subscription closed`() {
        val variable = Variable.IntegerVariable("value", 10)
        variableController.declare(variable)
        expression("@{value}").observe(expressionResolver) {}.close()
        val values = mutableListOf<String>()

        expression("@{value}").observeWithInitialValue(expressionResolver, values::add)
        variable.set(20)

        assertEquals(listOf("10", "20"), values)
    }

    @Test
    fun `variable source observers detach after a reactive property subscription closes`() {
        val parent = DivVariableController()
        val controller = DivVariableController(parent)
        val declarationObservers = mutableListOf<DeclarationObserver>()
        val resolver = createResolver(declarationObservers, controller)
        val executor = DivPropertyVariableExecutor(lazy { mock() }, mock(), resolver)
        val counter = spy(Variable.IntegerVariable("counter", 21))
        val observers = liveObservers(counter)
        parent.declare(counter)
        val counterX2 = property(
            name = "counterX2",
            valueType = DivEvaluableType.INTEGER,
            get = "@{counter * 2}"
        ).toVariable(resolver, resolver.variableSource, executor) { throw it }
        controller.declare(assertNotNull(counterX2))
        val values = mutableListOf<String>()
        val subscription = expression("@{counterX2}").observeWithInitialValue(resolver, values::add)
        counter.set(22)
        assertEquals(listOf("42", "44"), values)

        subscription.close()

        assertTrue(observers.isEmpty())
        assertTrue(declarationObservers.isEmpty())
    }

    @Test
    fun `a property declared after subscribing starts notifying its consumer`() {
        val counter = Variable.IntegerVariable("counter", 21)
        variableController.declare(counter)
        val values = mutableListOf<String>()
        expression("@{counterX2}").observe(expressionResolver, values::add)

        variableController.declare(createProperty())
        counter.set(22)

        assertEquals(listOf("42", "44"), values)
    }

    @Test
    fun `a removed property stops notifying its consumer`() {
        val reporter = TestReporter().apply { failOnError = false }
        val observerResolver = createExpressionResolver(reporter = reporter, variableController = variableController)
        val counter = Variable.IntegerVariable("counter", 21)
        variableController.declare(counter)
        val property = spy(createProperty())
        val observers = liveObservers(property)
        variableController.declare(property)
        var updates = 0
        intExpression("@{counterX2}", failOnError = false).observe(observerResolver) { updates++ }
        assertTrue(observers.isNotEmpty())

        variableController.removeAll("counterX2")
        val updatesAfterRemoval = updates
        counter.set(22)

        assertTrue(observers.isEmpty())
        assertEquals(updatesAfterRemoval, updates)
    }

    @Test
    fun `a redeclared property observes its new getter`() {
        val reporter = TestReporter().apply { failOnError = false }
        val observerResolver = createExpressionResolver(reporter = reporter, variableController = variableController)
        val counter = Variable.IntegerVariable("counter", 21)
        val replacement = Variable.IntegerVariable("replacement", 10)
        variableController.declare(counter, replacement)
        variableController.declare(createProperty())
        val values = mutableListOf<Any?>()
        intExpression("@{counterX2}", failOnError = false).observe(observerResolver) {
            values.add(variableController.get("counterX2")?.getValue())
        }
        variableController.removeAll("counterX2")

        variableController.declare(createProperty("@{replacement * 3}"))
        counter.set(22)
        replacement.set(11)

        assertEquals(listOf<Any?>(null, 30L, 33L), values)
    }

    @Test
    fun `closing during a declaration batch does not observe subsequent declarations`() {
        val first = Variable.IntegerVariable("first", 10)
        val second = spy(Variable.IntegerVariable("second", 20))
        lateinit var subscription: AutoCloseable
        subscription = intExpression("@{first}", failOnError = false).observe(expressionResolver) {
            subscription.close()
        }

        variableController.declare(first, second)

        verify(second, never()).addObserver(any())
    }

    @Test
    fun `closing from another callback detaches from the removed variable`() {
        val reporter = TestReporter().apply { failOnError = false }
        val observerResolver = createExpressionResolver(reporter = reporter, variableController = variableController)
        val variable = spy(Variable.IntegerVariable("value", 10))
        variableController.declare(variable)
        val firstResolver = createExpressionResolver(reporter = reporter, variableController = variableController)
        val resolverNotifiedNext = createExpressionResolver(reporter = reporter, variableController = variableController)
        lateinit var subscription: AutoCloseable
        intExpression("@{value}", failOnError = false).observe(firstResolver) { subscription.close() }
        intExpression("@{value}", failOnError = false).observe(resolverNotifiedNext) {}
        subscription = intExpression("@{value}", failOnError = false).observe(observerResolver) {}
        val observer = argumentCaptor<(Variable) -> Unit>()
        verify(variable, times(3)).addObserver(observer.capture())

        variableController.removeAll("value")

        verify(variable).removeObserver(observer.lastValue)
    }

    @Test
    fun `withPropertyNewValueVariable() shadows variable`() {
        variableController.declare(Variable.StringVariable("value", "initial value"))

        val expression = expression("@{value}")
        val expressionResolverWithNewValue = expressionResolver
            .withPropertyNewValueVariable(variableName = "value", value = "new value")

        assertEquals("new value", expression.evaluate(expressionResolverWithNewValue))
        assertEquals("initial value", expression.evaluate(expressionResolver))
    }

    @Test
    fun `close removes variable observers`() {
        val variable = Variable.IntegerVariable("value", 10)
        variableController.declare(variable)
        val values = mutableListOf<String>()
        expression("value = @{value}").observeWithInitialValue(expressionResolver, values::add)
        assertEquals(listOf("value = 10"), values)

        expressionResolver.close()

        variable.set(20)
        assertEquals(listOf("value = 10"), values)
    }

    @Test
    fun `close removes declaration observers`() {
        val reporter = TestReporter().apply { failOnError = false }
        val resolver = createExpressionResolver(
            reporter = reporter,
            variableController = variableController
        )
        val values = mutableListOf<String>()
        expression("@{value}", failOnError = false).observeWithInitialValue(resolver, values::add)
        assertEquals(listOf(""), values)

        resolver.close()

        val variable = Variable.StringVariable("value", "declared")
        variableController.declare(variable)
        variable.set("updated")
        assertEquals(listOf(""), values)
    }

    @Test
    fun `fresh resolver observes declarations after the previous resolver closes`() {
        val reporter = TestReporter().apply { failOnError = false }
        val resolver = createExpressionResolver(
            reporter = reporter,
            variableController = variableController
        )
        expression("@{first}", failOnError = false).observeWithInitialValue(resolver) {}
        resolver.close()

        val fresh = createExpressionResolver(reporter = reporter, variableController = variableController)
        val newValues = mutableListOf<String>()
        expression("@{second}", failOnError = false).observeWithInitialValue(fresh, newValues::add)
        val variable = Variable.StringVariable("second", "declared")
        variableController.declare(variable)
        variable.set("updated")

        assertEquals(listOf("", "declared", "updated"), newValues)
    }

    private fun createProperty(getter: String = "@{counter * 2}"): Variable = assertNotNull(
        property(
            name = "counterX2",
            valueType = DivEvaluableType.INTEGER,
            get = getter
        ).toVariable(expressionResolver, expressionResolver.variableSource, propertyVariableExecutor) { throw it }
    )

    private fun liveObservers(variable: Variable): Set<(Variable) -> Unit> {
        val observers = mutableSetOf<(Variable) -> Unit>()
        doAnswer {
            observers.add(it.getArgument(0))
            it.callRealMethod()
        }.whenever(variable).addObserver(any())
        doAnswer {
            observers.remove(it.getArgument<(Variable) -> Unit>(0))
            it.callRealMethod()
        }.whenever(variable).removeObserver(any())
        return observers
    }

    private fun createResolver(
        declarationObservers: MutableList<DeclarationObserver>,
        controller: DivVariableController = variableController,
    ): DivComposeExpressionResolver {
        val originalSource = controller.variableSource
        val source = object : VariableSource by originalSource {
            override fun observeDeclaration(observer: DeclarationObserver) {
                originalSource.observeDeclaration(observer)
                declarationObservers.add(observer)
            }

            override fun removeDeclarationObserver(observer: DeclarationObserver) {
                originalSource.removeDeclarationObserver(observer)
                declarationObservers.remove(observer)
            }
        }
        val sourceController = mock<DivVariableController> {
            on { variableSource } doReturn source
        }
        val provider = object : VariableAndConstantProvider by rootVariableProvider(controller) {
            override val controller = sourceController
        }
        return createExpressionResolver(variableProvider = provider)
    }

    private fun evaluate(expression: String): String {
        return expression(expression).evaluate(expressionResolver)
    }
}
