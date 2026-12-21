package com.yandex.div.parser.json.entity

import com.yandex.div.parser.json.ParsingException
import com.yandex.div.parser.json.ParsingExceptionReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class PropertyTest {
    private val case = entityTemplates("property")

    @Test
    fun `required property with value`() {
        val actual = case.parse("test_property_not_templated.json")

        assertRequiredProperty(actual)
    }

    @Test
    fun `required property with value in template`() {
        val actual = case.parse("test_property_without_link.json")

        assertRequiredProperty(actual)
    }

    @Test
    fun `required property with invalid value in template`() {
        assertFailsWith<ParsingException> {
            case.parse("test_property_without_link_invalid.json")
        }
    }

    @Test
    fun `required property with link`() {
        val actual = case.parse("test_property_with_link.json")

        assertRequiredProperty(actual)
    }

    @Test
    fun `required property with link to link`() {
        assertFailsWith<ParsingException> {
            case.parse("test_property_with_link_to_link.json")
        }
    }

    @Test
    fun `required property with link value in template`() {
        assertFailsWith<ParsingException> {
            case.parse("test_property_with_link_value_in_template.json")
        }
    }

    @Test
    fun `required property with link without value`() {
        assertFailsWith<ParsingException> {
            case.parse("test_property_with_link_missing_data.json")
        }
    }

    @Test
    fun `required property without value`() {
        assertFailsWith<ParsingException> {
            case.parse("test_property_without_link_missing_data.json")
        }
    }

    @Test
    fun `required property with overridden value`() {
        val actual = case.parse("test_property_with_override.json")

        assertRequiredProperty(actual)
    }

    @Test
    fun `required property with overridden value in template`() {
        val actual = case.parse("test_property_with_override_in_template.json")

        assertRequiredProperty(actual)
    }

    @Test
    fun `parsing fails when a complex property lacks its required value`() {
        val error = assertFailsWith<ParsingException> {
            case.parse("test_property_not_templated_invalid.json")
        }

        assertEquals(ParsingExceptionReason.DEPENDENCY_FAILED, error.reason)
        val cause = assertIs<ParsingException>(error.cause)
        assertEquals(ParsingExceptionReason.MISSING_VALUE, cause.reason)
    }

    @Test
    fun `parsing fails when a required property refers to an empty string`() {
        val error = assertFailsWith<ParsingException> {
            case.parse("test_property_with_link_invalid.json")
        }

        assertEquals(ParsingExceptionReason.INVALID_VALUE, error.reason)
    }

    @Test
    fun `parsing fails when the entity type is unknown`() {
        val error = assertFailsWith<ParsingException> {
            case.parse("test_property_unknown_type.json")
        }

        assertEquals(ParsingExceptionReason.MISSING_TEMPLATE, error.reason)
    }

    @Test
    fun `parsing fails when a template inherits from an unknown type`() {
        val error = assertFailsWith<ParsingException> {
            case.parse("test_property_template_unknown_type.json")
        }

        assertEquals(ParsingExceptionReason.MISSING_TEMPLATE, error.reason)
    }
}
