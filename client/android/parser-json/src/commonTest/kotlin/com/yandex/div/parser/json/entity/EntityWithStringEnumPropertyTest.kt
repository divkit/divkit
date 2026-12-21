package com.yandex.div.parser.json.entity

import com.yandex.div.model.EntityWithStringEnumProperty
import com.yandex.div.parser.json.ParsingException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EntityWithStringEnumPropertyTest {
    private val parser = JsonParserComponent().entityWithStringEnumPropertyJsonEntityParser

    @Test
    fun `property value is set`() {
        val json = """{ "property": "second" }"""

        val entity = parser.parse(json)

        assertEquals(
            EntityWithStringEnumProperty.Property.SECOND,
            entity.property.evaluate(),
        )
    }

    @Test
    fun `null property value`() {
        val json = """{ }"""

        assertFailsWith<ParsingException> { parser.parse(json) }
    }
}
