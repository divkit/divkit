package com.yandex.div.runtime.expression

import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.DataArray
import com.yandex.div.core.type.DataObject
import com.yandex.div.core.type.Url
import com.yandex.div.model.expression.ConstantExpressionList
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.expression.MutableExpressionList
import com.yandex.div.model.expression.StringConstantExpression
import com.yandex.div.model.value.TYPE_HELPER_COLOR
import com.yandex.div.model.value.TYPE_HELPER_DICT
import com.yandex.div.model.value.TYPE_HELPER_STRING
import com.yandex.div.runtime.variable.Variable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ExpressionResolverImplTest {

    @Test
    fun `expression with string function`() {
        ScopeTestVariables().resolver().use { resolver ->
            assertEquals("length = 9", expression("length = @{len('123456789')}").evaluate(resolver))
        }
    }

    @Test
    fun `string field converter receives a model URL`() {
        val expression = MutableExpression<Url, String>(
            expressionKey = "text",
            rawExpression = "@{toUrl('https://example.com')}",
            converter = { "Open $it" },
            validator = { true },
            typeHelper = TYPE_HELPER_STRING,
        )
        ScopeTestVariables().resolver().use { resolver ->
            assertEquals("Open https://example.com", expression.evaluate(resolver))
        }
    }

    @Test
    fun `the shared color type passes through expression evaluation`() {
        val color = Color.rgb(10, 20, 30)
        val variables = ScopeTestVariables().apply { declare(Variable.ColorVariable("color", color)) }
        val expression = MutableExpression<Any, Color>(
            expressionKey = "color",
            rawExpression = "@{color}",
            converter = null,
            validator = { true },
            typeHelper = TYPE_HELPER_COLOR,
        )
        variables.resolver().use { resolver ->
            assertEquals(color, expression.evaluate(resolver))
        }
    }

    @Test
    fun `constant strings retain escapes and string literals process them`() {
        val text = "\\@{name}"
        ScopeTestVariables().resolver().use { resolver ->
            assertEquals(text, Expression.constant(text).evaluate(resolver))
            assertEquals(listOf(text), ConstantExpressionList(listOf(text)).evaluate(resolver))
            assertEquals("@{name}", StringConstantExpression(text).evaluate(resolver))
        }
    }

    @Test
    fun `string literal observation delivers the original text`() {
        val literal = StringConstantExpression("\\@{name}")
        val received = mutableListOf<String>()
        ScopeTestVariables().resolver().use { resolver ->
            literal.observeWithInitialValue(resolver, received::add).close()
        }
        assertEquals(listOf("\\@{name}"), received)
    }

    @Test
    fun `failed escape processing is reported once per expression instance`() {
        val literal = StringConstantExpression("\\x", "fallback")
        val errors = mutableListOf<Exception>()
        ScopeTestVariables().resolver(logger = EvaluationErrorLogger(errors::add)).use { resolver ->
            assertEquals("fallback", literal.evaluate(resolver))
        }
        ScopeTestVariables().resolver(logger = EvaluationErrorLogger(errors::add)).use { resolver ->
            assertEquals("fallback", literal.evaluate(resolver))
        }
        assertEquals(1, errors.size)
    }

    @Test
    fun `dict expression converts external dict with nested containers`() {
        val data = DataObject.of(
            mapOf("items" to DataArray.of(listOf("item", null)), "missing" to null)
        )
        val scope = ExpressionScope(ScopeTestVariables(), TestExpressionConstants(mapOf("data" to data)))
        val expression = MutableExpression<Any, JsonObject>(
            expressionKey = "data",
            rawExpression = "@{data}",
            converter = null,
            validator = { true },
            typeHelper = TYPE_HELPER_DICT,
        )
        ExpressionResolverImpl(scope).use { resolver ->
            assertEquals("""{"items":["item",null],"missing":null}""", expression.evaluate(resolver).toString())
        }
    }

    @Test
    fun `expression uses scoped stored values`() {
        val scope = ExpressionScope(
            variables = ScopeTestVariables(),
            storedValues = { name, scope -> "saved".takeIf { name == "title" && scope == "card" } },
        )
        ExpressionResolverImpl(scope).use { resolver ->
            val expression = expression("@{getStoredStringValue('title', 'card', 'fallback')}")
            assertEquals("saved", expression.evaluate(resolver))
        }
    }

    @Test
    fun `observed value changes when a variable is declared later`() {
        val variables = ScopeTestVariables()
        val received = mutableListOf<String>()
        variables.resolver().use { resolver ->
            expression("@{name}").observeWithInitialValue(resolver) { received += it }.use {
                variables["name"] = "first"
                variables["name"] = null
                variables["name"] = "second"
            }
            variables["name"] = "ignored"
        }
        assertEquals(listOf("", "first", "first", "second"), received)
    }

    @Test
    fun `observed value follows a dynamic variable name`() {
        val variables = ScopeTestVariables().apply {
            this["selector"] = "first"
            this["first"] = "one"
            this["second"] = "two"
        }
        val received = mutableListOf<String>()
        variables.resolver().use { resolver ->
            expression("@{getStringValue(selector, '')}").observeWithInitialValue(resolver) { received += it }
            val subscriptionCount = variables.declarationObservers.size
            variables["selector"] = "second"
            assertEquals(subscriptionCount, variables.declarationObservers.size)
            variables["first"] = "ignored"
            variables["second"] = "updated"
            variables["selector"] = "first"
            variables["first"] = "final"
        }
        assertEquals(listOf("one", "two", "updated", "ignored", "final"), received)
        assertEquals(0, variables.declarationObservers.size)
    }

    @Test
    fun `numeric selector does not subscribe to a variable of that name`() {
        val variables = ScopeTestVariables().apply {
            this["selector"] = 42L
            this["42"] = "initial"
        }
        var notifications = 0
        variables.resolver().use { resolver ->
            expression("@{getStringValue(selector, 'fallback')}").observe(resolver) { notifications++ }.use {
                variables["42"] = "changed"
            }
        }
        assertEquals(0, notifications)
    }

    @Test
    fun `nested dynamic names replace their intermediate and final subscriptions`() {
        val variables = ScopeTestVariables().apply {
            this["selector"] = "firstName"
            this["firstName"] = "first"
            this["secondName"] = "second"
            this["first"] = "one"
            this["second"] = "two"
        }
        val received = mutableListOf<String>()
        variables.resolver().use { resolver ->
            val expression = expression("@{getStringValue(getStringValue(selector, ''), '')}")
            expression.observeWithInitialValue(resolver, received::add).use {
                val subscriptionCount = variables.declarationObservers.size
                variables["selector"] = "secondName"
                assertEquals(subscriptionCount, variables.declarationObservers.size)
                variables["firstName"] = "obsolete"
                variables["first"] = "ignored"
                variables["second"] = "updated"
            }
        }
        assertEquals(listOf("one", "two", "updated"), received)
    }

    @Test
    fun `closing in the initial scalar callback leaves no subscription`() {
        val variables = ScopeTestVariables().apply { this["name"] = "first" }
        val resolver = variables.resolver()
        expression("@{name}").observeWithInitialValue(resolver) {
            assertEquals(1, variables.declarationObservers.size)
            resolver.close()
        }

        assertEquals(0, variables.declarationObservers.size)
    }

    @Test
    fun `an update from the initial scalar callback is delivered`() {
        val variables = ScopeTestVariables().apply { this["name"] = "first" }
        val received = mutableListOf<String>()
        variables.resolver().use { resolver ->
            expression("@{name}").observeWithInitialValue(resolver) { value ->
                received += value
                if (value == "first") variables["name"] = "second"
            }.close()
        }
        assertEquals(listOf("first", "second"), received)
    }

    @Test
    fun `failed initial scalar callback releases its subscription`() {
        val variables = ScopeTestVariables().apply { this["name"] = "first" }
        variables.resolver().use { resolver ->
            assertFailsWith<IllegalStateException> {
                expression("@{name}").observeWithInitialValue(resolver) { error("Callback failed") }
            }
            assertEquals(0, variables.declarationObservers.size)
        }
    }

    @Test
    fun `failed initial list callback releases its item subscriptions`() {
        val variables = ScopeTestVariables().apply { this["name"] = "first" }
        val list = MutableExpressionList("items", listOf(expression("@{name}"))) { true }
        variables.resolver().use { resolver ->
            assertFailsWith<IllegalStateException> {
                list.observeWithInitialValue(resolver) { error("Callback failed") }
            }
            assertEquals(0, variables.declarationObservers.size)
        }
    }

    @Test
    fun `list callback receives the initial snapshot and later values`() {
        val variables = ScopeTestVariables().apply { this["name"] = "first" }
        val list = MutableExpressionList(
            "items",
            listOf(Expression.constant("fixed"), expression("@{name}")),
        ) { true }
        val received = mutableListOf<List<String>>()
        variables.resolver().use { resolver ->
            list.observeWithInitialValue(resolver) { received += it }.use {
                variables["name"] = "second"
            }
        }
        assertEquals(listOf(listOf("fixed", "first"), listOf("fixed", "second")), received)
    }

    @Test
    fun `list observer waits for a valid snapshot while other subscribers are notified`() {
        val variables = ScopeTestVariables().apply { this["name"] = "invalid" }
        val item = expression("@{name}")
        val list = MutableExpressionList("items", listOf(item)) { it.single() == "valid" }
        val receivedLists = mutableListOf<List<String>>()
        val receivedItems = mutableListOf<String>()
        variables.resolver().use { resolver ->
            list.observeWithInitialValue(resolver, receivedLists::add)
            item.observe(resolver, receivedItems::add)
            variables["name"] = "still invalid"

            assertEquals(emptyList(), receivedLists)
            assertEquals(listOf("still invalid"), receivedItems)
            variables["name"] = "valid"
        }
        assertEquals(listOf(listOf("valid")), receivedLists)
        assertEquals(listOf("still invalid", "valid"), receivedItems)
    }

    private fun expression(rawExpression: String) = MutableExpression<Any, String>(
        expressionKey = "text",
        rawExpression = rawExpression,
        converter = null,
        validator = { true },
        typeHelper = TYPE_HELPER_STRING,
    )
}
