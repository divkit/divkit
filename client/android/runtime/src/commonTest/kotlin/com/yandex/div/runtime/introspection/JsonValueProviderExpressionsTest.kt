package com.yandex.div.runtime.introspection

import com.yandex.div.core.introspection.ValueType
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.DataArray
import com.yandex.div.core.type.DataObject
import com.yandex.div.core.type.DateTime
import com.yandex.div.core.type.Url
import com.yandex.div.runtime.expression.ExpressionResolverImpl
import com.yandex.div.runtime.expression.ExpressionScope
import com.yandex.div.runtime.expression.ScopeTestVariables
import com.yandex.div.runtime.expression.TestExpressionConstants
import com.yandex.div.runtime.variable.Variable
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class JsonValueProviderExpressionsTest {
    private val variables = ScopeTestVariables()
    private val resolver = variables.resolver()
    private val dynamic = JsonValueProvider(
        JsonObject("""{"text":"@{getStringValue(pointer, 'default')}"}"""),
        resolver
    )
    private val params = JsonValueProvider(
        JsonObject(
            """{
                "count": "@{amount}",
                "title": "Total: @{amount}",
                "nested": {"title": "@{name}"},
                "items": ["@{amount + 1}"],
                "config": "@{settings}",
                "broken": "@{"
            }"""
        ),
        resolver
    )

    @AfterTest
    fun tearDown() {
        resolver.close()
    }

    @Test
    fun `reading an object leaves nested expressions untouched`() {
        variables["name"] = "Anna"

        val nested = params.get(ValueType.Object, "nested").getOrThrow()

        assertEquals("@{name}", nested?.opt("title"))
        assertTrue(variables.requests.isEmpty())
    }

    @Test
    fun `a path cannot traverse an intermediate expression`() {
        val result = params.get(ValueType.String, "config", "title")

        assertTrue(result.isFailure)
        assertTrue(variables.requests.isEmpty())
    }

    @Test
    fun `get evaluates a nested field without subscribing`() {
        variables["name"] = "Anna"

        val title = params.get(ValueType.String, "nested", "title").getOrThrow()

        assertEquals("Anna", title)
        assertTrue(variables.declarationObservers.isEmpty())
    }

    @Test
    fun `string interpolation includes the variable value`() {
        variables["amount"] = 4L

        assertEquals("Total: 4", params.get(ValueType.String, "title").getOrThrow())
    }

    @Test
    fun `get evaluates an expression at an array index`() {
        variables["amount"] = 4L

        assertEquals(5L, params.get(ValueType.Integer, "items", "0").getOrThrow())
    }

    @Test
    fun `an integer expression can be read as a number`() {
        variables["amount"] = 4L

        assertEquals(4.0, params.get(ValueType.Number, "count").getOrThrow())
    }

    @Test
    fun `an expression returning negative zero is read as false`() {
        val provider = JsonValueProvider(JsonObject("""{"flag":"@{-0.0}"}"""), resolver)

        assertFalse(assertNotNull(provider.get(ValueType.Boolean, "flag").getOrThrow()))
    }

    @Test
    fun `a standalone integer expression is not implicitly stringified`() {
        variables["amount"] = 4L

        assertTrue(params.get(ValueType.String, "count").isFailure)
    }

    @Test
    fun `expression results preserve core values and do not trigger another evaluation`() {
        val settings = DataObject.of(mapOf("title" to "@{name}"))
        val tags = DataArray.of(listOf("a", "b"))
        val date = DateTime.create(0L)
        val url = Url.absolute("https://example.org")
        val constants = TestExpressionConstants(
            mapOf("settings" to settings, "tags" to tags, "date" to date, "url" to url)
        )
        val source = JsonObject(
            """{"config":"@{settings}", "tags":"@{tags}", "date":"@{date}", "url":"@{url}"}"""
        )
        ExpressionResolverImpl(ExpressionScope(variables, constants)).use { scopedResolver ->
            val provider = JsonValueProvider(source, scopedResolver)
            assertSame(settings, provider.get(ValueType.Object, "config").getOrThrow())
            assertSame(tags, provider.get(ValueType.Array, "tags").getOrThrow())
            assertEquals(date, provider.get(ValueType.DateTime, "date").getOrThrow())
            assertEquals(url, provider.get(ValueType.Url, "url").getOrThrow())
        }
    }

    @Test
    fun `a URL variable preserves a relative reference`() {
        variables.declare(Variable.UrlVariable("img", Url.relative("/img/a.png")))
        val provider = JsonValueProvider(JsonObject("""{"src":"@{img}"}"""), resolver)

        val url = provider.get(ValueType.Url, "src").getOrThrow()

        assertEquals("/img/a.png", url?.toString())
    }

    @Test
    fun `observing a URL variable preserves unescaped spaces on update`() {
        val image = Variable.UrlVariable("img", Url.absolute("https://example.org"))
        variables.declare(image)
        val provider = JsonValueProvider(JsonObject("""{"src":"@{img}"}"""), resolver)
        val urls = mutableListOf<String?>()

        provider.observe(ValueType.Url, "src") { urls.add(it.getOrThrow()?.toString()) }.use {
            image.set(Url.wrap("https://example.org/?q=a b"))
        }

        assertEquals(listOf<String?>("https://example.org", "https://example.org/?q=a b"), urls)
    }

    @Test
    fun `reading a color variable preserves its alpha channel`() {
        val color = Color.parse("#804080FF")
        variables.declare(Variable.ColorVariable("tint", color))
        val provider = JsonValueProvider(JsonObject("""{"color":"@{tint}"}"""), resolver)

        assertEquals(color, provider.get(ValueType.Color, "color").getOrThrow())
    }

    @Test
    fun `a malformed expression fails without a default value`() {
        assertTrue(params.get(ValueType.String, "broken").isFailure)
    }

    @Test
    fun `an unresolved variable fails without a default value`() {
        assertTrue(params.get(ValueType.Integer, "count").isFailure)
    }

    @Test
    fun `malformed expressions report one failure without observing their inputs`() {
        val provider = JsonValueProvider(JsonObject("""{"text":"@{amount + }"}"""), resolver)
        val results = mutableListOf<Result<Long?>>()

        provider.observe(ValueType.Integer, "text", onChanged = results::add).use {
            assertTrue(variables.declarationObservers.isEmpty())
            variables["amount"] = 1L
        }

        assertTrue(results.single().isFailure)
    }

    @Test
    fun `empty adjacent expressions report one failure without subscribing`() {
        val provider = JsonValueProvider(JsonObject("""{"text":"@{}@{}"}"""), resolver)
        val results = mutableListOf<Result<String?>>()

        provider.observe(ValueType.String, "text", onChanged = results::add).use {
            assertTrue(results.single().isFailure)
            assertTrue(variables.declarationObservers.isEmpty())
        }
    }

    @Test
    fun `subscription delivers initial result failures and recovery until closed`() {
        val values = mutableListOf<Result<Long?>>()
        val subscription = params.observe(ValueType.Integer, "count") { values.add(it) }

        assertTrue(values.single().isFailure)
        variables["amount"] = 2L
        variables["amount"] = null
        variables["amount"] = 3L
        variables["other"] = 0L
        subscription.close()
        subscription.close()
        variables["amount"] = 4L

        assertEquals(4, values.size)
        assertEquals(2L, values[1].getOrThrow())
        assertTrue(values[2].isFailure)
        assertEquals(3L, values[3].getOrThrow())
        assertTrue(variables.declarationObservers.isEmpty())
    }

    @Test
    fun `a type error does not end the subscription or reuse the last value`() {
        variables["amount"] = 1L
        val results = mutableListOf<Result<Boolean?>>()
        params.observe(ValueType.Boolean, "count", onChanged = results::add).use {
            variables["amount"] = 2L
            variables["amount"] = 0L
        }

        assertEquals(3, results.size)
        assertTrue(assertNotNull(results[0].getOrThrow()))
        assertTrue(results[1].isFailure)
        assertFalse(assertNotNull(results[2].getOrThrow()))
        assertTrue(variables.declarationObservers.isEmpty())
    }

    @Test
    fun `a missing variable name cannot leave a subscription active after close`() {
        val results = mutableListOf<Result<String?>>()
        val subscription = dynamic.observe(ValueType.String, "text") { results.add(it) }

        assertTrue(results.single().isFailure)
        subscription.close()
        assertTrue(variables.declarationObservers.isEmpty())
        variables["pointer"] = "message"
        assertEquals(1, results.size)
    }

    @Test
    fun `a dynamic subscription recovers when its variable name becomes available`() {
        val results = mutableListOf<Result<String?>>()
        val subscription = dynamic.observe(ValueType.String, "text") { results.add(it) }
        assertTrue(results.single().isFailure)

        variables["pointer"] = "message"
        assertEquals("default", results.last().getOrThrow())
        variables["message"] = "hello"
        assertEquals("hello", results.last().getOrThrow())

        subscription.close()
        assertTrue(variables.declarationObservers.isEmpty())
    }

    @Test
    fun `switching the variable name detaches the old target and avoids duplicate updates`() {
        variables["pointer"] = "first"
        variables["first"] = "one"
        variables["second"] = "two"
        val results = mutableListOf<String?>()
        val subscription = dynamic.observe(ValueType.String, "text") {
            results.add(it.getOrThrow())
        }

        variables["default"] = "unrelated"
        variables["pointer"] = "second"
        variables["first"] = "ignored"
        variables["second"] = "updated"
        variables["pointer"] = "first"
        variables["first"] = "final"
        subscription.close()

        assertEquals(listOf<String?>("one", "two", "updated", "ignored", "final"), results)
        assertTrue(variables.declarationObservers.isEmpty())
    }

    @Test
    fun `closing one subscription leaves the other active`() {
        variables["amount"] = 1L
        val integers = mutableListOf<Long?>()
        val numbers = mutableListOf<Double?>()
        val first = params.observe(ValueType.Integer, "count") { integers.add(it.getOrThrow()) }
        val second = params.observe(ValueType.Number, "count") { numbers.add(it.getOrThrow()) }

        variables["amount"] = 2L
        first.close()
        first.close()
        variables["amount"] = 3L
        second.close()

        assertEquals(listOf<Long?>(1L, 2L), integers)
        assertEquals(listOf<Double?>(1.0, 2.0, 3.0), numbers)
        assertTrue(variables.declarationObservers.isEmpty())
    }

    @Test
    fun `escaped placeholders remain literal and have no subscriptions`() {
        val provider = JsonValueProvider(JsonObject("""{"text":"\\@{amount}"}"""), resolver)
        val results = mutableListOf<String?>()

        val subscription = provider.observe(ValueType.String, "text") {
            results.add(it.getOrThrow())
        }
        variables["amount"] = 1L

        assertEquals(listOf<String?>("@{amount}"), results)
        assertTrue(variables.declarationObservers.isEmpty())
        subscription.close()
    }

    @Test
    fun `a failing initial callback releases the subscription`() {
        assertFailsWith<IllegalStateException> {
            params.observe(ValueType.Integer, "count") { error("Callback failed") }
        }
        assertTrue(variables.declarationObservers.isEmpty())
    }

    @Test
    fun `reading an expression after the resolver closes returns a failure`() {
        variables["amount"] = 1L
        resolver.close()

        assertTrue(params.get(ValueType.Integer, "count").isFailure)
    }

    @Test
    fun `observing an expression after the resolver closes fails once without subscribing`() {
        variables["amount"] = 1L
        resolver.close()
        val results = mutableListOf<Result<Long?>>()

        params.observe(ValueType.Integer, "count", onChanged = results::add).use {
            assertTrue(results.single().isFailure)
            assertTrue(variables.declarationObservers.isEmpty())
        }
    }

    @Test
    fun `closing the resolver stops notifications and releases the subscription`() {
        variables["amount"] = 1L
        val results = mutableListOf<Long?>()
        val subscription = params.observe(ValueType.Integer, "count") {
            results.add(it.getOrThrow())
        }

        resolver.close()
        variables["amount"] = 2L
        subscription.close()

        assertEquals(listOf<Long?>(1L), results)
        assertTrue(variables.declarationObservers.isEmpty())
    }

    @Test
    fun `an update from the initial callback is delivered`() {
        variables["amount"] = 1L
        val results = mutableListOf<Long?>()
        params.observe(ValueType.Integer, "count") {
            val value = it.getOrThrow()
            results.add(value)
            if (value == 1L) variables["amount"] = 2L
        }.close()

        assertEquals(listOf<Long?>(1L, 2L), results)
        assertTrue(variables.declarationObservers.isEmpty())
    }
}
