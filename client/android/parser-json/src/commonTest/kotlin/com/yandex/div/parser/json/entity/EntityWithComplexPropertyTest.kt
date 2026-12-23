package com.yandex.div.parser.json.entity

import com.yandex.div.core.type.Url
import com.yandex.div.parser.json.ParsingException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EntityWithComplexPropertyTest {
    private val parser = JsonParserComponent().entityWithComplexPropertyJsonEntityParser

    @Test
    fun `property value is set`() {
        val json = """{
            "property": {
                "value": "https://ya.ru"
            }
        }"""

        val entity = parser.parse(json)

        assertEquals(Url.absolute("https://ya.ru"), entity.property.value.evaluate())
    }

    @Test
    fun `null property value`() {
        val json = """{ }"""

        assertFailsWith<ParsingException> { parser.parse(json) }
    }

    @Test
    fun `invalid property`() {
        val json = """{
            "property": {
                "value": 1
            }
        }"""

        assertFailsWith<ParsingException> { parser.parse(json) }
    }
}
