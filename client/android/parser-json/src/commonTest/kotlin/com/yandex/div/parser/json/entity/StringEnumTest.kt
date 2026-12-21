package com.yandex.div.parser.json.entity

import com.yandex.div.parser.json.ParsingException
import kotlin.test.Test
import kotlin.test.assertFailsWith

class StringEnumTest {
    private val case = entityTemplates("string_enum_property")

    @Test
    fun `string enum property with reference is parsed correctly`() {
        val actual = case.parse("test_string_enum_property_with_link.json")

        assertStringEnumProperty(actual)
    }

    @Test
    fun `string enum property without reference is parsed correctly`() {
        val actual = case.parse("test_string_enum_property_without_link.json")

        assertStringEnumProperty(actual)
    }

    @Test
    fun `missing string enum property with reference parsing fails`() {
        assertFailsWith<ParsingException> {
            case.parse("test_string_enum_property_with_link_missing_data.json")
        }
    }

    @Test
    fun `missing string enum property without reference parsing fails`() {
        assertFailsWith<ParsingException> {
            case.parse("test_string_enum_property_without_link_missing_data.json")
        }
    }

    @Test
    fun `string enum property with override is parsed correctly`() {
        val actual = case.parse("test_string_enum_property_with_override.json")

        assertStringEnumProperty(actual)
    }

    @Test
    fun `string enum property without template is parsed correctly`() {
        val actual = case.parse("test_string_enum_property_not_templated.json")

        assertStringEnumProperty(actual)
    }
}
