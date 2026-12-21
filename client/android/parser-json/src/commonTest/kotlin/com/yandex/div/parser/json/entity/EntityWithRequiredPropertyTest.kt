package com.yandex.div.parser.json.entity

import com.yandex.div.parser.json.ParsingException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EntityWithRequiredPropertyTest {
    private val parser = JsonParserComponent().entityWithRequiredPropertyJsonEntityParser

    @Test
    fun `property value is set`() {
        val json = """{ "property": "Some text" }"""

        val entity = parser.parse(json)

        assertEquals("Some text", entity.property.evaluate())
    }

    @Test
    fun `invalid property type`() {
        val json = """{ "property": [ "Some text" ] }"""

        assertFailsWith<ParsingException> { parser.parse(json) }
    }

    @Test
    fun `null property value`() {
        val json = """{ }"""

        assertFailsWith<ParsingException> { parser.parse(json) }
    }
}
