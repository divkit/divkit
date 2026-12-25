package com.yandex.div.runtime.expression

import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.value.TYPE_HELPER_INT
import com.yandex.div.model.value.TYPE_HELPER_STRING
import com.yandex.div.model.value.TypeHelper
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DynamicVariableObservationTest {
    private val variables = ScopeTestVariables().apply {
        this["selector"] = "first"
        this["first"] = "one"
        this["second"] = "two"
    }
    private val resolver = variables.resolver()

    @AfterTest
    fun tearDown() {
        resolver.close()
    }

    @Test
    fun `a static dependency stays active when a dynamic lookup stops using it`() {
        val values = mutableListOf<String>()
        val expression = expression("@{first}/@{getStringValue(selector, '')}", TYPE_HELPER_STRING)

        expression.observe(resolver, values::add).use {
            variables["first"] = "a"
            variables["selector"] = "second"
            variables["first"] = "b"
            variables["selector"] = "first"
            variables["second"] = "inactive"
        }

        assertEquals(listOf("a/a", "a/two", "b/two", "b/b"), values)
    }

    @Test
    fun `a variable named like an expression has independent observers`() {
        variables["len(first)"] = "initial"
        val lengths = mutableListOf<Long>()
        val values = mutableListOf<String>()
        val lookup = expression("@{getStringValue('len(first)', '')}", TYPE_HELPER_STRING)

        expression("@{len(first)}", TYPE_HELPER_INT).observe(resolver, lengths::add).use {
            lookup.observe(resolver, values::add).use {
                variables["first"] = "next"
                variables["len(first)"] = "updated"
            }
        }

        assertEquals(listOf(4L), lengths)
        assertEquals(listOf("updated"), values)
    }

    @Test
    fun `closing one observer leaves the other tracking the current target`() {
        val expression = expression("@{getStringValue(selector, '')}", TYPE_HELPER_STRING)
        val left = mutableListOf<String>()
        val right = mutableListOf<String>()

        expression.observe(resolver, left::add).use {
            val subscription = expression.observe(resolver, right::add)
            variables["selector"] = "second"
            subscription.close()
            subscription.close()
            variables["first"] = "inactive"
            variables["second"] = "updated"
        }

        assertEquals(listOf("two", "updated"), left)
        assertEquals(listOf("two"), right)
        assertEquals(0, variables.declarationObservers.size)
    }

    private fun <T : Any> expression(raw: String, type: TypeHelper<T>) = MutableExpression<Any, T>(
        expressionKey = "text",
        rawExpression = raw,
        converter = null,
        validator = { true },
        typeHelper = type,
    )
}
