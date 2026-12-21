package com.yandex.div.parser.json.entity

import com.yandex.div.core.json.JsonObject
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class EntityWithOptionalPropertyTest {
    private val parser = JsonParserComponent().entityWithOptionalPropertyJsonEntityParser

    @Test
    fun `property value is set`() {
        val json = """{ "property": "Some text" }"""

        val entity = parser.parse(json)

        assertEquals("Some text", assertNotNull(entity.property).evaluate())
    }

    @Test
    fun `invalid value type`() {
        val json = """{ "value": [ "Some text" ] }"""

        val entity = parser.parse(json)

        assertNull(entity.property)
    }

    @Test
    fun `error in value is logged`() {
        val json = """{ "property": [ "Some text" ] }"""

        val logger = ParsingErrorLogger { throw AssertionError(it.message, it) }
        assertFailsWith<AssertionError> {
            parser.value.deserialize(EntityParsingEnvironment(logger), JsonObject(json))
        }
    }

    @Test
    fun `null property value`() {
        val json = """{ }"""

        val entity = parser.parse(json)

        assertNull(entity.property)
    }

    @Test
    fun `optional string is ignored and an error is logged when given an array`() {
        val json = """{"property":["Some text"]}"""

        val entity = parser.parse(json, expectedErrors = 1)

        assertNull(entity.property)
    }
}
