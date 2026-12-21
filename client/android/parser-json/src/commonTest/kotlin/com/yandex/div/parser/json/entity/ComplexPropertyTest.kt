package com.yandex.div.parser.json.entity

import com.yandex.div.parser.json.ParsingException
import com.yandex.div.parser.json.ParsingExceptionReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class ComplexPropertyTest {
    private val case = entityTemplates("complex_property")

    @Test
    fun `required complex property with reference is parsed correctly`() {
        val actual = case.parse("test_complex_property_with_link.json")

        assertComplexProperty(actual)
    }

    @Test
    fun `required complex property without reference is parsed correctly`() {
        val actual = case.parse("test_complex_property_without_link.json")

        assertComplexProperty(actual)
    }

    @Test
    fun `required complex property with internal reference is parsed correctly`() {
        val actual = case.parse("test_complex_property_with_internal_link.json")

        assertComplexProperty(actual)
    }

    @Test
    fun `when data for required complex property with reference is missing parsing fails`() {
        assertFailsWith<ParsingException> {
            case.parse("test_complex_property_with_link_missing_data.json")
        }
    }

    @Test
    fun `when data for required complex property without reference is missing parsing fails`() {
        assertFailsWith<ParsingException> {
            case.parse("test_complex_property_without_link_missing_data.json")
        }
    }

    @Test
    fun `when data for required complex property with internal reference is missing parsing fails`(
    ) {
        assertFailsWith<ParsingException> {
            case.parse("test_complex_property_with_internal_link_missing_data.json")
        }
    }

    @Test
    fun `required complex property without template is parsed correctly`() {
        val actual = case.parse("test_complex_property_not_templated.json")

        assertComplexProperty(actual)
    }

    @Test
    fun `when required complex property is invalid parsing fails`() {
        assertFailsWith<ParsingException> {
            case.parse("test_invalid_complex_property_not_templated.json")
        }
    }

    @Test
    fun `required complex property uses the overridden internal reference`() {
        val actual = case.parse(
            "test_complex_property_with_internal_link_override_in_template.json",
        )

        assertComplexProperty(actual)
    }

    @Test
    fun `required complex property uses the reference overridden in a derived template`() {
        val actual = case.parse("test_complex_property_with_override_in_template.json")

        assertComplexProperty(actual)
    }

    @Test
    fun `parsing fails when a complex property uses an indirect internal reference`() {
        val error = assertFailsWith<ParsingException> {
            case.parse("test_complex_property_with_link_to_internal_link.json")
        }

        assertEquals(ParsingExceptionReason.DEPENDENCY_FAILED, error.reason)
        val cause = assertIs<ParsingException>(error.cause)
        assertEquals(ParsingExceptionReason.MISSING_VALUE, cause.reason)
    }
}
