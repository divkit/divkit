package com.yandex.div.parser.json.entity

import com.yandex.div.model.Entity
import com.yandex.div.model.EntityWithStringEnumPropertyWithDefaultValue
import com.yandex.div.parser.json.ParsingException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class EntityWithEntityArrayPropertyTest {
    private val parser = JsonParserComponent().entityWithArrayJsonEntityParser

    @Test
    fun `homogeneous array`() {
        val json = """{
            "array": [
                {
                    "type": "entity_with_required_property",
                    "property": "Some text 1"
                },
                {
                    "type": "entity_with_required_property",
                    "property": "Some text 2"
                }
             ]
        }"""

        val entity = parser.parse(json)

        assertEquals(2, entity.array.size)
        val first = assertIs<Entity.WithRequiredProperty>(entity.array[0])
        assertEquals("Some text 1", first.value.property.evaluate())
        val second = assertIs<Entity.WithRequiredProperty>(entity.array[1])
        assertEquals("Some text 2", second.value.property.evaluate())
    }

    @Test
    fun `heterogeneous array`() {
        val json = """{
            "array": [
                {
                    "type": "entity_with_required_property",
                    "property": "Some text 1"
                },
                {
                    "type": "entity_with_string_enum_property_with_default_value"
                }
             ]
        }"""

        val entity = parser.parse(json)

        assertEquals(2, entity.array.size)
        val first = assertIs<Entity.WithRequiredProperty>(entity.array[0])
        assertEquals("Some text 1", first.value.property.evaluate())
        val second = assertIs<Entity.WithStringEnumPropertyWithDefaultValue>(entity.array[1]).value
        assertEquals(
            EntityWithStringEnumPropertyWithDefaultValue.Value.SECOND,
            second.value.evaluate(),
        )
    }

    @Test
    fun `invalid object in array`() {
        val json = """{
            "array": [
                {
                    "type": "entity_with_required_property",
                    "property": "Some text 1"
                },
                {
                    "type": "entity_with_required_property"
                },
                {
                    "type": "entity_with_required_property",
                    "property": "Some text 3"
                }
             ]
        }"""

        val entity = parser.parse(json, expectedErrors = 1)

        assertEquals(2, entity.array.size)
        val first = assertIs<Entity.WithRequiredProperty>(entity.array[0])
        assertEquals("Some text 1", first.value.property.evaluate())
        val second = assertIs<Entity.WithRequiredProperty>(entity.array[1])
        assertEquals("Some text 3", second.value.property.evaluate())
    }

    @Test
    fun `null property value`() {
        val json = """{ }"""

        assertFailsWith<ParsingException> { parser.parse(json) }
    }
}
