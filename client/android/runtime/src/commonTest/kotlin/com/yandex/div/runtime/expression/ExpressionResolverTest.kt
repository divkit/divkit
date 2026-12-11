package com.yandex.div.runtime.expression

import com.yandex.div.core.type.Url
import com.yandex.div.core.type.DateTime
import com.yandex.div.model.DivEvaluableType
import com.yandex.div.model.DivFunction
import com.yandex.div.model.DivFunctionArgument
import com.yandex.div.model.PropertyVariable
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.value.ExpressionValueConversion
import com.yandex.div.model.value.TYPE_HELPER_COLOR
import com.yandex.div.model.value.TYPE_HELPER_STRING
import com.yandex.div.model.value.alwaysValid
import com.yandex.div.model.value.json.ANY_TO_URL_REFERENCE
import com.yandex.div.model.value.json.TYPE_HELPER_URL_REFERENCE
import com.yandex.div.runtime.variable.PropertyDelegate
import com.yandex.div.runtime.variable.PropertyVariableExecutor
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.runtime.variable.parseGet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExpressionResolverTest {

    @Test
    fun `ExpressionResolverImpl re-evaluates an eligible expression on every lookup`() {
        val variables = ScopeTestVariables().apply { this["name"] = "first" }
        val expression = expression("@{name}")
        ExpressionResolverImpl(ExpressionScope(variables)).use { resolver ->
            expression.evaluate(resolver)
            variables.requests.clear()
            expression.evaluate(resolver)

            assertEquals(listOf("name"), variables.requests)
            assertTrue(variables.declarationObservers.isEmpty())
        }
    }

    @Test
    fun `resolver observes declarations and releases its source when the subscription closes`() {
        val variables = ScopeTestVariables()
        val received = mutableListOf<String>()
        variables.resolver().use { resolver ->
            expression("@{name}").observe(resolver) { received += it }.use {
                variables["name"] = "first"
                variables["name"] = null
                variables["name"] = "second"
            }
            variables["name"] = "third"

            assertEquals(listOf("first", "first", "second"), received)
            assertTrue(variables.declarationObservers.isEmpty())
        }
    }

    @Test
    fun `resolver observes a scoped constant that shadows a variable`() {
        val variables = ScopeTestVariables().apply { this["name"] = "outside" }
        val callbacks = mutableListOf<() -> Unit>()
        var constant = "inside"
        val constants = object : ExpressionConstants {
            override fun get(name: String): String? = constant.takeIf { name == "name" }

            override fun observe(name: String, callback: () -> Unit): AutoCloseable {
                callbacks += callback
                return AutoCloseable { callbacks -= callback }
            }
        }
        val received = mutableListOf<String>()
        ExpressionResolverImpl(ExpressionScope(variables, constants)).use { resolver ->
            expression("@{name}").observeWithInitialValue(resolver) { received += it }
            variables["name"] = "changed outside"
            constant = "changed inside"
            callbacks.toList().forEach { it() }

            assertEquals(listOf("inside", "changed inside"), received)
        }
        assertTrue(callbacks.isEmpty())
    }

    @Test
    fun `resolver observes a property declared after subscription and releases its getter`() {
        val variables = ScopeTestVariables().apply { this["backing"] = "initial" }
        val received = mutableListOf<String>()
        variables.resolver().use { resolver ->
            val executor = object : PropertyVariableExecutor by PropertyVariableExecutor.STUB {
                override fun evaluate(getExpression: Expression<*>): Any =
                    getExpression.evaluate(resolver)

                override fun observe(getExpression: Expression<*>, onChange: () -> Unit): AutoCloseable =
                    getExpression.observe(resolver) { onChange() }
            }
            val delegate = PropertyDelegate(
                variableName = "property",
                valueType = DivEvaluableType.STRING,
                getExpression = expression("@{backing}"),
                setActions = null,
                newValueVarName = "new_value",
                executor = executor,
            )
            expression("@{property}").observe(resolver) { received += it }.use {
                variables.declare(Variable.PropertyVariable("property", DivEvaluableType.STRING, delegate))
                variables["backing"] = "updated"
            }
            variables["backing"] = "ignored"

            assertEquals(listOf("initial", "updated"), received)
            assertTrue(variables.declarationObservers.isEmpty())
        }
    }

    @Test
    fun `property getter rejects a dynamically resolved self-reference`() {
        val variables = ScopeTestVariables().apply { this["selector"] = "property" }
        val property = PropertyVariable(
            get = Expression.constant("@{getStringValue(selector, '')}"),
            name = "property",
            valueType = DivEvaluableType.STRING,
        )
        val errors = mutableListOf<Exception>()
        variables.resolver().use { resolver ->
            val expression = property.parseGet(resolver, variables, EvaluationErrorLogger { errors += it })

            assertNull(expression)
            assertEquals("Property variable 'property' has cycle in 'get' expression.", errors.single().message)
        }
    }

    @Test
    fun `URL property getter passes the evaluator value to a plain converter`() {
        val relativeUrl = Url.createUnchecked("details")
        val variables = ScopeTestVariables().apply {
            declare(Variable.UrlVariable("destination", relativeUrl))
        }
        val property = PropertyVariable(
            get = MutableExpression<String, String>(
                expressionKey = "get",
                rawExpression = "@{destination}",
                converter = null,
                validator = alwaysValid(),
                typeHelper = TYPE_HELPER_STRING,
                valueConversion = ExpressionValueConversion(
                    urlConverter = { ANY_TO_URL_REFERENCE(it) },
                    urlTypeHelper = TYPE_HELPER_URL_REFERENCE,
                    colorTypeHelper = TYPE_HELPER_COLOR,
                    propertyUrlParser = Url::create,
                ),
            ),
            name = "property",
            valueType = DivEvaluableType.URL,
        )
        variables.resolver().use { resolver ->
            val getter = assertNotNull(property.parseGet(resolver, variables, EvaluationErrorLogger.LOG))

            assertEquals(relativeUrl, getter.evaluate(resolver))
        }
    }

    @Test
    fun `unresolved datetime property defaults to the local Unix epoch`() {
        val variables = ScopeTestVariables()
        val property = PropertyVariable(
            get = Expression.constant("@{missing}"),
            name = "property",
            valueType = DivEvaluableType.DATETIME,
        )
        variables.resolver().use { resolver ->
            val expression = assertNotNull(property.parseGet(resolver, variables, EvaluationErrorLogger.LOG))

            assertEquals(DateTime.createLocal(0L), expression.evaluate(resolver))
        }
    }

    @Test
    fun `resolver evaluates local functions with scoped stored values`() {
        val function = DivFunction(
            arguments = listOf(DivFunctionArgument("input", DivEvaluableType.STRING)),
            body = "Title: @{input}",
            name = "formatTitle",
            returnType = DivEvaluableType.STRING,
        )
        val scope = ExpressionScope(
            variables = ScopeTestVariables(),
            storedValues = { name, scope -> "Saved".takeIf { name == "title" && scope == "card" } },
            functions = listOf(function),
        )
        ExpressionResolverImpl(scope).use { resolver ->
            val expression = expression("@{formatTitle(getStoredStringValue('title', 'card', ''))}")

            assertEquals("Title: Saved", expression.evaluate(resolver))
        }
    }

    @Test
    fun `local function body cannot read a card variable`() {
        val function = DivFunction(
            arguments = emptyList(),
            body = "@{title}",
            name = "readTitle",
            returnType = DivEvaluableType.STRING,
        )
        val variables = ScopeTestVariables().apply { this["title"] = "Card title" }
        val errors = mutableListOf<Exception>()
        val scope = ExpressionScope(variables, functions = listOf(function), logger = EvaluationErrorLogger(errors::add))
        ExpressionResolverImpl(scope).use { resolver ->
            assertEquals("", expression("@{readTitle()}").evaluate(resolver))
            assertEquals(1, errors.size)
            assertTrue(variables.requests.isEmpty())
        }
    }

    private fun expression(raw: String) = MutableExpression<String, String>(
        expressionKey = "text",
        rawExpression = raw,
        converter = null,
        validator = alwaysValid(),
        typeHelper = TYPE_HELPER_STRING,
    )
}
