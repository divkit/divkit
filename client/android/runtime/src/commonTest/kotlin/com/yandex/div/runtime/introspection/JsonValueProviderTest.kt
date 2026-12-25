package com.yandex.div.runtime.introspection

import com.yandex.div.core.introspection.ValueType
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.runtime.expression.ScopeTestVariables
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class JsonValueProviderTest {
    private val resolver = ScopeTestVariables().resolver()
    private val source = JsonObject(
        """{
            "items": [{"title":"first", "id":42}, null],
            "0": "key",
            "price": 42.5,
            "code": "042",
            "enabled": true,
            "off": 0,
            "on": 1,
            "color": "#ff0000",
            "url": "https://example.org",
            "empty": null
        }"""
    )
    private val params = JsonValueProvider(source, resolver)

    @AfterTest
    fun tearDown() {
        resolver.close()
    }

    @Test
    fun `empty path returns the original container without evaluating nested fields`() {
        val array = JsonArray("""[{"title":"@{title}"}]""")
        val provider = JsonValueProvider(array, resolver)

        assertSame(array, provider.get(ValueType.Array).getOrThrow())
        assertSame(source, params.get(ValueType.Object).getOrThrow())
        val nested = provider.get(ValueType.Object, "0").getOrThrow()
        assertEquals("@{title}", nested?.opt("title"))
        assertTrue(provider.get(ValueType.Object).isFailure)
    }

    @Test
    fun `numeric keys are indexes only inside arrays`() {
        assertEquals("key", params.get(ValueType.String, "0").getOrThrow())
        assertEquals(
            "first",
            params.get(ValueType.String, "items", "0", "title").getOrThrow()
        )
        assertEquals(42L, params.get(ValueType.Integer, "items", "0", "id").getOrThrow())
        assertEquals(42.0, params.get(ValueType.Number, "items", "0", "id").getOrThrow())
    }

    @Test
    fun `json containers retain null and large integers`() {
        val root = JsonObject("""{"a":[null,4294967296]}""")
        val provider = JsonValueProvider(root, resolver)

        assertNull(provider.get(ValueType.Integer, "a", "0").getOrThrow())
        assertEquals(4294967296L, provider.get(ValueType.Integer, "a", "1").getOrThrow())
    }

    @Test
    fun `missing and null fields return successful null`() {
        val empty = JsonValueProvider(null, resolver)

        assertNull(empty.get(ValueType.Object).getOrThrow())
        assertNull(params.get(ValueType.String, "absent", "title").getOrThrow())
        assertNull(params.get(ValueType.String, "empty").getOrThrow())
        assertNull(params.get(ValueType.String, "items", "1").getOrThrow())
        assertNull(params.get(ValueType.String, "items", "2").getOrThrow())
    }

    @Test
    fun `array indices must contain decimal digits and fit in an Int`() {
        for (index in listOf("", "-1", "+0", "1.5", "title", "2147483648")) {
            assertTrue(params.get(ValueType.String, "items", index).isFailure, "index '$index'")
        }
    }

    @Test
    fun `traversing a scalar reports the failing path`() {
        val error = params.get(ValueType.String, "items", "0", "id", "value")
        assertTrue(error.exceptionOrNull()?.message.orEmpty().contains("items.0.id.value"))
    }

    @Test
    fun `incompatible field types fail without coercion`() {
        assertTrue(params.get(ValueType.Integer, "price").isFailure)
        assertTrue(params.get(ValueType.Integer, "code").isFailure)
        assertTrue(params.get(ValueType.Color, "code").isFailure)
        assertTrue(params.get(ValueType.Boolean, "price").isFailure)
        assertTrue(params.get(ValueType.String, "enabled").isFailure)
    }

    @Test
    fun `numeric strings preserve leading zeros`() {
        assertEquals("042", params.get(ValueType.String, "code").getOrThrow())
    }

    @Test
    fun `a fractional number retains its fractional part`() {
        assertEquals(42.5, params.get(ValueType.Number, "price").getOrThrow())
    }

    @Test
    fun `booleans accept JSON flags and numeric zero and one`() {
        assertTrue(assertNotNull(params.get(ValueType.Boolean, "enabled").getOrThrow()))
        assertFalse(assertNotNull(params.get(ValueType.Boolean, "off").getOrThrow()))
        assertTrue(assertNotNull(params.get(ValueType.Boolean, "on").getOrThrow()))
    }

    @Test
    fun `negative zero in JSON is read as false`() {
        val provider = JsonValueProvider(JsonObject("""{"flag":-0.0}"""), resolver)

        assertFalse(assertNotNull(provider.get(ValueType.Boolean, "flag").getOrThrow()))
    }

    @Test
    fun `a six digit color is opaque`() {
        val color = params.get(ValueType.Color, "color").getOrThrow()
        assertEquals(0xFFFF0000.toInt(), color?.toArgb())
    }

    @Test
    fun `a URL string retains its original spelling`() {
        val url = params.get(ValueType.Url, "url").getOrThrow()
        assertEquals("https://example.org", url?.toString())
    }

    @Test
    fun `URL strings preserve relative paths and unescaped spaces`() {
        for (reference in listOf("/img/a.png", "https://example.org/?q=a b")) {
            val provider = JsonValueProvider(JsonObject("""{"url":"$reference"}"""), resolver)

            val url = provider.get(ValueType.Url, "url").getOrThrow()

            assertEquals(reference, url?.toString())
        }
    }

    @Test
    fun `an invalid DivKit escape in a string constant fails the read`() {
        val provider = JsonValueProvider(JsonObject("""{"pattern":"\\d+"}"""), resolver)

        assertTrue(provider.get(ValueType.String, "pattern").isFailure)
    }

    @Test
    fun `reading a constant after the resolver closes returns a failure`() {
        resolver.close()

        assertTrue(params.get(ValueType.String, "code").isFailure)
    }

    @Test
    fun `observing a constant after the resolver closes delivers one failure`() {
        resolver.close()

        assertTrue(observeString("code").isFailure)
    }

    @Test
    fun `observe delivers a string constant immediately`() {
        assertEquals("042", observeString("code").getOrThrow())
    }

    @Test
    fun `observe delivers successful null for a missing field immediately`() {
        assertNull(observeString("absent").getOrThrow())
    }

    @Test
    fun `observe delivers a failure for an incompatible type immediately`() {
        assertTrue(observeString("items").isFailure)
    }

    private fun observeString(key: String): Result<String?> {
        val results = mutableListOf<Result<String?>>()
        val subscription = params.observe(ValueType.String, key, onChanged = results::add)
        val result = subscription.use { results.single() }
        subscription.close()
        return result
    }
}
