package com.yandex.div.parser.json.entity

import kotlin.test.Test
import kotlin.test.assertEquals

class EntityWithComplexPropertyWithDefaultValueTest {
    private val parser =
        JsonParserComponent().entityWithComplexPropertyWithDefaultValueJsonEntityParser

    @Test
    fun `property value is set`() {
        val json = """{
            "property": {
                "value": "Some text"
            }
        }"""

        val entity = parser.parse(json)

        assertEquals("Some text", entity.property.value.evaluate())
    }

    @Test
    fun `null property value resolves as default value`() {
        val json = """{ }"""

        val entity = parser.parse(json)

        assertEquals("Default text", entity.property.value.evaluate())
    }
}
