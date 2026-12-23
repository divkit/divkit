package com.yandex.div.parser.json.entity

import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EntityWithSimplePropertiesTest {
    private val parser = JsonParserComponent().entityWithSimplePropertiesJsonEntityParser

    @Test
    fun `string value`() {
        val json = """{ "string": "Some text" }"""

        val entity = parser.parse(json)

        assertEquals("Some text", assertNotNull(entity.string).evaluate())
    }

    @Test
    fun `integer value`() {
        val json = """{ "integer": 20 }"""

        val entity = parser.parse(json)

        assertEquals(20L, entity.integer.evaluate())
    }

    @Test
    fun `double value as integer`() {
        val json = """{ "integer": 20.0 }"""

        val entity = parser.parse(json)

        assertEquals(20L, entity.integer.evaluate())
    }

    @Test
    fun `double value`() {
        val json = """{ "double": 20.123 }"""

        val entity = parser.parse(json)

        assertEquals(20.123, assertNotNull(entity.double).evaluate(), 0.0)
    }

    @Test
    fun `integer value as double`() {
        val json = """{ "double": 20 }"""

        val entity = parser.parse(json)

        assertEquals(20.0, assertNotNull(entity.double).evaluate(), 0.0)
    }

    @Test
    fun `positive integer value`() {
        val json = """{ "positive_integer": 20 }"""

        val entity = parser.parse(json)

        assertEquals(20L, assertNotNull(entity.positiveInteger).evaluate())
    }

    @Test
    fun `invalid positive integer value`() {
        val json = """{ "positive_integer": 0 }"""

        val entity = parser.parse(json, expectedErrors = 1)

        assertNull(entity.positiveInteger)
    }

    @Test
    fun `1 as true`() {
        val json = """{ "boolean": 1 }"""

        val entity = parser.parse(json)

        assertTrue(assertNotNull(entity.boolean).evaluate())
    }

    @Test
    fun `0 as false`() {
        val json = """{ "boolean": 0 }"""

        val entity = parser.parse(json)

        assertFalse(assertNotNull(entity.boolean).evaluate())
    }

    @Test
    fun `random integer value as null`() {
        val json = """{ "boolean": 123 }"""

        val entity = parser.parse(json, expectedErrors = 1)

        assertNull(entity.boolean)
    }

    @Test
    fun `double value as true`() {
        val json = """{ "boolean": 1.0 }"""

        val entity = parser.parse(json)

        assertTrue(assertNotNull(entity.boolean).evaluate())
    }

    @Test
    fun `Url value`() {
        val json = """{ "url": "https://yandex.ru" }"""

        val entity = parser.parse(json)

        assertEquals(Url.absolute("https://yandex.ru"), assertNotNull(entity.url).evaluate())
    }

    @Test
    fun `Color without alpha value`() {
        val json = """{ "color": "#BBCCDD" }"""

        val entity = parser.parse(json)

        assertEquals(Color.parse("#BBCCDD"), assertNotNull(entity.color).evaluate())
    }

    @Test
    fun `Color with alpha value`() {
        val json = """{ "color": "#AABBCCDD" }"""

        val entity = parser.parse(json)

        assertEquals(Color.parse("#AABBCCDD"), assertNotNull(entity.color).evaluate())
    }

    @Test
    fun `invalid Color value`() {
        val json = """{ "color": "#ABBCCDD" }"""

        val entity = parser.parse(json, expectedErrors = 1)

        assertNull(entity.color)
    }

    @Test
    fun `RGB color is opaque when alpha is omitted`() {
        val json = """{"color":"#BBCCDD"}"""

        val entity = parser.parse(json)

        assertEquals(Color.argb(0xFF, 0xBB, 0xCC, 0xDD), assertNotNull(entity.color).evaluate())
    }
}
