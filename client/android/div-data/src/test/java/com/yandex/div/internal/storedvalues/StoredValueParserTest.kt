package com.yandex.div.internal.storedvalues

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.type.Url
import com.yandex.div.data.StoredValue
import com.yandex.div.data.StoredValue.Type
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(InternalApi::class)
class StoredValueParserTest {
    private val errors = mutableListOf<String>()
    private val parser = StoredValueParser { errors += it }

    @Test
    fun `untyped action preserves absolute URLs including custom schemes`() {
        for (url in listOf("https://example.org/a%20b?x=1", "app://details")) {
            val result = parser.parse(Type.URL, "destination", url)
            assertEquals(StoredValue.UrlStoredValue("destination", Url.absolute(url)), result)
        }
        assertTrue(errors.isEmpty())
    }

    @Test
    fun `untyped action rejects malformed URL escapes with one error`() {
        val result = parser.parse(Type.URL, "destination", "https://example.org/%ZZ")

        assertNull(result)
        assertEquals(listOf("Failed to parse stored value: https://example.org/%ZZ"), errors)
    }

    @Test
    fun `untyped action rejects a relative URL with one error`() {
        val result = parser.parse(Type.URL, "destination", "details/item")

        assertNull(result)
        assertEquals(listOf("Failed to parse stored value: details/item"), errors)
    }

    @Test
    fun `numeric boolean outside zero and one is rejected`() {
        val result = parser.parse(Type.BOOLEAN, "enabled", "2")

        assertNull(result)
        assertEquals(listOf("Failed to parse stored value: 2"), errors)
    }

    @Test
    fun `unsupported type is reported separately from malformed values`() {
        val result = parser.parse(Type.ARRAY, "items", "[]")

        assertNull(result)
        assertEquals(listOf("Invalid stored value type: ARRAY"), errors)
    }
}
