package com.yandex.div.parser.json.entity

import com.yandex.div.model.Entity
import com.yandex.div.model.EntityWithStringEnumProperty
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class EntityWithEntityPropertyTest {
    private val parser = JsonParserComponent().entityWithEntityPropertyJsonEntityParser

    @Test
    fun `property value is set`() {
        val json = """{
            "entity": {
                "type": "entity_with_required_property",
                "property": "Some text"
            }
        }"""

        val entity = parser.parse(json)

        val nested = assertIs<Entity.WithRequiredProperty>(entity.entity)
        assertEquals("Some text", nested.value.property.evaluate())
    }

    @Test
    fun `invalid value resoles as default value`() {
        val json = """{
            "entity": {
                "type": "entity_with_required_property"
            }
        }"""

        val entity = parser.parse(json, expectedErrors = 1)

        val nested = assertIs<Entity.WithStringEnumProperty>(entity.entity)
        assertEquals(
            EntityWithStringEnumProperty.Property.SECOND,
            nested.value.property.evaluate(),
        )
    }

    @Test
    fun `null value resolves as default value`() {
        val json = """{ }"""

        val entity = parser.parse(json)

        val nested = assertIs<Entity.WithStringEnumProperty>(entity.entity)
        assertEquals(
            EntityWithStringEnumProperty.Property.SECOND,
            nested.value.property.evaluate(),
        )
    }
}
