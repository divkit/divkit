package com.yandex.div.parser.json.entity

import com.yandex.div.core.json.JsonObject
import com.yandex.div.parser.json.ParsingException
import com.yandex.div.parser.json.ParsingExceptionReason
import com.yandex.div.parser.json.logger.ParsingErrorLogger
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ParsingErrorLoggerTest {
    private val errors = mutableListOf<ParsingException>()
    private val templateIds = mutableListOf<String>()
    private val environment = EntityParsingEnvironment(object : ParsingErrorLogger {
        override fun logError(error: Exception) {
            errors.add(assertIs<ParsingException>(error))
        }

        override fun logTemplateError(error: Exception, templateId: String) {
            templateIds.add(templateId)
            logError(error)
        }
    })
    private val parsers = environment.parsers

    @Test
    fun `error when optional property has invalid value`() {
        val json = JsonObject("""{ "property": 123 }""")
        val entity = parsers.entityWithOptionalPropertyJsonEntityParser.value
            .deserialize(environment, json)

        assertNull(entity.property)
        assertTrue(templateIds.isEmpty())
        assertTypeMismatch(errors.single(), json, "property")
    }

    @Test
    fun `no error when optional property has null value`() {
        val json = JsonObject("""{ "property": null }""")
        val entity = parsers.entityWithOptionalPropertyJsonEntityParser.value
            .deserialize(environment, json)

        assertNull(entity.property)
        assertTrue(errors.isEmpty())
    }

    @Test
    fun `error when optional complex property has has null value`() {
        val json = JsonObject("""{ "property": { "value": null } }""")
        val entity = parsers.entityWithOptionalComplexPropertyJsonEntityParser.value
            .deserialize(environment, json)

        assertNull(entity.property)
        assertTrue(templateIds.isEmpty())
        val error = errors.single()
        assertEquals(ParsingExceptionReason.DEPENDENCY_FAILED, error.reason)
        assertEquals(json, error.source)
        val cause = assertIs<ParsingException>(error.cause)
        assertEquals(ParsingExceptionReason.MISSING_VALUE, cause.reason)
        assertEquals("Value for key 'value' is missing", cause.message)
        assertEquals(json.getObject("property"), cause.source)
    }

    @Test
    fun `no error when required property has invalid value`() {
        val json = JsonObject("""{ "property": 123 }""")
        val error = assertFailsWith<ParsingException> {
            parsers.entityWithRequiredPropertyJsonEntityParser.value.deserialize(environment, json)
        }

        assertTypeMismatch(error, json, "property")
        assertTrue(errors.isEmpty())
    }

    @Test
    fun `no error when required property has null value`() {
        val json = JsonObject("""{ "property": null }""")
        val error = assertFailsWith<ParsingException> {
            parsers.entityWithRequiredPropertyJsonEntityParser.value.deserialize(environment, json)
        }

        assertEquals(ParsingExceptionReason.MISSING_VALUE, error.reason)
        assertEquals(json, error.source)
        assertTrue(errors.isEmpty())
    }

    @Ignore
    @Test
    fun `error when template without type`() {
        val json = JsonObject("""{ "template1": { } }""")
        environment.parseTemplates(json)

        assertEquals(listOf("template1"), templateIds)
        val error = errors.single()
        assertEquals("Value for key 'type' is missing", error.message)
        assertEquals(json.getObject("template1"), error.source)
    }

    @Test
    fun `error when template has invalid optional property value`() {
        val json = JsonObject("""{
                "template1": {
                    "type": "entity_with_optional_property",
                    "property": 123
                }
            }""")
        environment.parseTemplates(json)

        assertEquals(listOf("template1"), templateIds)
        assertTypeMismatch(errors.single(), json.getObject("template1"), "property")
    }

    @Test
    fun `error when template has invalid link`() {
        val json = JsonObject("""{
                "template1": {
                    "type": "entity_with_optional_property",
                    "${'$'}property": 123
                }
            }""")
        environment.parseTemplates(json)

        assertEquals(listOf("template1"), templateIds)
        assertTypeMismatch(errors.single(), json.getObject("template1"), "\$property")
    }

    @Test
    fun `multiple errors when errors in multiple templates`() {
        val json = JsonObject("""{
                "template1": {
                    "type": "entity_with_optional_property",
                    "property": 123
                },
                "template2": {
                    "type": "entity_with_optional_property",
                    "property": 123
                }
            }""")
        environment.parseTemplates(json)

        assertEquals(listOf("template1", "template2"), templateIds)
        assertEquals(2, errors.size)
        assertTypeMismatch(errors[0], json.getObject("template1"), "property")
        assertTypeMismatch(errors[1], json.getObject("template2"), "property")
    }

    @Test
    fun `missing template type is logged without a template id`() {
        val templates = JsonObject("""{"template1":{}}""")

        environment.parseTemplates(templates)

        val error = errors.single()
        assertEquals(ParsingExceptionReason.MISSING_VALUE, error.reason)
        assertEquals("Value for key 'type' is missing", error.message)
        assertEquals(templates.getObject("template1"), error.source)
        assertTrue(templateIds.isEmpty())
    }

    @Test
    fun `property and reference errors are attributed to their respective templates`() {
        val templates = JsonObject("""
            {
                "template1": {"type":"entity_with_optional_property","property":123},
                "template2": {"type":"entity_with_optional_property","${'$'}property":123}
            }
        """.trimIndent())

        environment.parseTemplates(templates)

        assertEquals(listOf("template1", "template2"), templateIds)
        assertEquals(2, errors.size)
        assertTypeMismatch(errors[0], templates.getObject("template1"), "property")
        assertTypeMismatch(errors[1], templates.getObject("template2"), "\$property")
    }

    private fun assertTypeMismatch(error: ParsingException, json: JsonObject, key: String) {
        assertEquals(ParsingExceptionReason.TYPE_MISMATCH, error.reason)
        assertEquals("Value for key '$key' has wrong type kotlin.Int", error.message)
        assertEquals(json, error.source)
    }
}
