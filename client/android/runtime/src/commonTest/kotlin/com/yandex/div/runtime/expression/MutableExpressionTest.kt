package com.yandex.div.runtime.expression

import com.yandex.div.core.type.Url
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.expression.MutableExpressionList
import com.yandex.div.model.value.TYPE_HELPER_STRING
import com.yandex.div.model.value.TYPE_HELPER_URL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Tests for [MutableExpression] and [MutableExpressionList] fallbacks. */
class MutableExpressionTest {

    @Test
    fun `strict evaluation neither uses nor changes the last valid value`() {
        val expression = mutableExpression("@{domain}")
        val variables = ScopeTestVariables().apply { this["domain"] = "initial" }
        variables.resolver().use { resolver ->
            assertEquals("initial", expression.evaluate(resolver))
            variables["domain"] = "current"
            assertEquals("current", resolver.resolve(expression))

            variables["domain"] = null
            assertFailsWith<EvaluationException> { resolver.resolve(expression) }
            assertEquals("initial", expression.evaluate(resolver))
        }
    }

    @Test
    fun `once resolved expression cannot be resolved last valid value is used`() {
        val initialValue = "yandex.ru"
        val expression = mutableExpression("@{domain}") { it == initialValue }
        val variables = ScopeTestVariables().apply { this["domain"] = initialValue }
        variables.resolver().use { resolver ->
            assertEquals(initialValue, expression.evaluate(resolver))
            variables["domain"] = "invalid"
            assertEquals(initialValue, expression.evaluate(resolver))
        }
    }

    @Test
    fun `once resolved expression becomes corrupted last valid value is used`() {
        val initialValue = "http://yandex.ru/mail"
        val expression = mutableExpression("http://@{host}/@{path}") { it == initialValue }
        val variables = ScopeTestVariables().apply {
            this["host"] = "yandex.ru"
            this["path"] = "mail"
        }
        variables.resolver().use { resolver ->
            assertEquals(initialValue, expression.evaluate(resolver))
            variables["path"] = null
            assertEquals(initialValue, expression.evaluate(resolver))
        }
    }

    @Test
    fun `field default is used before the first successful evaluation`() {
        val expression = MutableExpression<String, String>(
            expressionKey = "text",
            rawExpression = "@{missing}",
            converter = null,
            validator = { true },
            typeHelper = TYPE_HELPER_STRING,
            fieldDefaultValue = Expression.constant("default"),
        )
        ScopeTestVariables().resolver().use { resolver ->
            assertEquals("default", expression.evaluate(resolver))
        }
    }

    @Test
    fun `a URL rejected by the model uses the last valid URL`() {
        val initialValue = Url.absolute("https://example.com")
        val expression = MutableExpression<Any, Url>(
            expressionKey = "url",
            rawExpression = "@{url}",
            converter = null,
            validator = { true },
            typeHelper = TYPE_HELPER_URL,
        )
        val values = mutableMapOf<String, Any>("url" to initialValue)
        val scope = ExpressionScope(ScopeTestVariables(), TestExpressionConstants(values))
        ExpressionResolverImpl(scope).use { resolver ->
            assertEquals(initialValue, expression.evaluate(resolver))
            values["url"] = Url.wrap("https://")
            assertEquals(initialValue, expression.evaluate(resolver))
        }
    }

    @Test
    fun `resolvers share the last valid result of the same expression`() {
        val expression = mutableExpression("@{name}")
        ScopeTestVariables().apply { this["name"] = "saved" }.resolver().use { resolver ->
            assertEquals("saved", expression.evaluate(resolver))
        }
        ScopeTestVariables().resolver().use { resolver ->
            assertEquals("saved", expression.evaluate(resolver))
        }
    }

    @Test
    fun `resolvers share the last validated list after the first resolver closes`() {
        val list = MutableExpressionList("items", listOf(mutableExpression("@{name}"))) {
            it.single() == "valid"
        }
        ScopeTestVariables().apply { this["name"] = "valid" }.resolver().use { resolver ->
            assertEquals(listOf("valid"), list.evaluate(resolver))
        }
        ScopeTestVariables().apply { this["name"] = "invalid" }.resolver().use { resolver ->
            assertEquals(listOf("valid"), list.evaluate(resolver))
        }
    }

    @Test
    fun `an invalid list throws when no fallback has been saved`() {
        val list = MutableExpressionList("items", listOf(mutableExpression("@{name}"))) { false }
        ScopeTestVariables().resolver().use { resolver ->
            assertFailsWith<EvaluationException> { list.evaluate(resolver) }
        }
    }

    private fun mutableExpression(
        rawExpression: String,
        validator: (String) -> Boolean = { true },
    ) = MutableExpression<String, String>(
        expressionKey = "text",
        rawExpression = rawExpression,
        validator = validator,
        converter = { it },
        typeHelper = TYPE_HELPER_STRING,
    )
}
