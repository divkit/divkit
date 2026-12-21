package com.yandex.div.parser.json.entity

import com.yandex.div.model.EntityWithStringEnumPropertyWithDefaultValue
import kotlin.test.Test
import kotlin.test.assertEquals

class EntityWithStringEnumPropertyWithDefaultValueTest {
    private val parser =
        JsonParserComponent().entityWithStringEnumPropertyWithDefaultValueJsonEntityParser

    @Test
    fun `property value is set`() {
        val json = """{ "value": "third" }"""

        val entity = parser.parse(json)

        assertEquals(
            EntityWithStringEnumPropertyWithDefaultValue.Value.THIRD,
            entity.value.evaluate(),
        )
    }

    @Test
    fun `invalid value resolves as default value`() {
        val json = """{ "value": "no value" }"""

        val entity = parser.parse(json, expectedErrors = 1)

        assertEquals(
            EntityWithStringEnumPropertyWithDefaultValue.Value.SECOND,
            entity.value.evaluate(),
        )
    }

    @Test
    fun `invalid value type resolves as default value`() {
        val json = """{ "value": [ "first" ] }"""

        val entity = parser.parse(json, expectedErrors = 1)

        assertEquals(
            EntityWithStringEnumPropertyWithDefaultValue.Value.SECOND,
            entity.value.evaluate(),
        )
    }

    @Test
    fun `null value resolves as default value`() {
        val json = """{ }"""

        val entity = parser.parse(json)

        assertEquals(
            EntityWithStringEnumPropertyWithDefaultValue.Value.SECOND,
            entity.value.evaluate(),
        )
    }
}
