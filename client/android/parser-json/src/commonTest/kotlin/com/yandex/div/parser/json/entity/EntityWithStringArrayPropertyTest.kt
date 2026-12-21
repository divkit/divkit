package com.yandex.div.parser.json.entity

import com.yandex.div.parser.json.ParsingException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EntityWithStringArrayPropertyTest {
    private val parser = JsonParserComponent().entityWithStringArrayPropertyJsonEntityParser

    @Test
    fun `valid array`() {
        val json = """{
            "array": [
                "Some text 1",
                "Some text 2"
             ]
        }"""

        val entity = parser.parse(json)
        val array = entity.array.evaluate()

        assertEquals(2, array.size)
        assertEquals("Some text 1", array[0])
        assertEquals("Some text 2", array[1])
    }

    @Test
    fun `invalid object in array`() {
        val json = """{
            "array": [
                "Some text 1",
                123,
                "Some text 3"
             ]
        }"""

        val entity = parser.parse(json, expectedErrors = 1)
        val array = entity.array.evaluate()

        assertEquals(2, array.size)
        assertEquals("Some text 1", array[0])
        assertEquals("Some text 3", array[1])
    }

    @Test
    fun `array of expressions`() {
        val json = """{
            "array": [
                "@{expression_1}",
                "@{expression_2}",
                "@{expression_3}"
             ]
        }"""

        val entity = parser.parse(json)
        val array = entity.array.evaluate(expectedErrors = 3)

        assertEquals(3, array.size)

        val typeDefault = ""
        assertEquals(typeDefault, array[0])
        assertEquals(typeDefault, array[1])
        assertEquals(typeDefault, array[2])
    }

    @Test
    fun `mixed array from expressions and values`() {
        val json = """{
            "array": [
                "@{expression_1}",
                "Some Text 2",
                "@{expression_3}"
             ]
        }"""

        val entity = parser.parse(json)
        val array = entity.array.evaluate(expectedErrors = 2)

        assertEquals(3, array.size)

        val typeDefault = ""
        assertEquals(typeDefault, array[0])
        assertEquals("Some Text 2", array[1])
        assertEquals(typeDefault, array[2])
    }

    @Test
    fun `null property value`() {
        val json = """{ }"""

        assertFailsWith<ParsingException> { parser.parse(json) }
    }
}
