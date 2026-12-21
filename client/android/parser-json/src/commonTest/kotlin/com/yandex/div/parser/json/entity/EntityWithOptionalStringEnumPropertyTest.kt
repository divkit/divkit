package com.yandex.div.parser.json.entity

import com.yandex.div.model.EntityWithOptionalStringEnumProperty
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EntityWithOptionalStringEnumPropertyTest {
    private val parser = JsonParserComponent().entityWithOptionalStringEnumPropertyJsonEntityParser

    @Test
    fun `property value is set`() {
        val json = """{ "property": "second" }"""

        val entity = parser.parse(json)

        assertEquals(
            EntityWithOptionalStringEnumProperty.Property.SECOND,
            entity.property?.evaluate(),
        )
    }

    @Test
    fun `null property value`() {
        val json = """{ }"""

        val entity = parser.parse(json)

        assertNull(entity.property)
    }
}
