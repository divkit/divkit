package com.yandex.div.parser.json.entity

import com.yandex.div.model.Entity
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNull

class OptionalStringEnumTest {
    private val case = entityTemplates("optional_string_enum_property")

    @Test
    fun `optional string enum property with reference is parsed correctly`() {
        val actual = case.parse("test_optional_string_enum_property_with_link.json")

        assertOptionalStringEnumProperty(actual)
    }

    @Test
    fun `optional string enum property without reference is parsed correctly`() {
        val actual = case.parse("test_optional_string_enum_property_without_link.json")

        assertOptionalStringEnumProperty(actual)
    }

    @Test
    fun `missing optional string enum property with reference is parsed correctly`() {
        val actual = case.parse("test_optional_string_enum_property_with_link_missing_data.json")

        assertNull(assertIs<Entity.WithOptionalStringEnumProperty>(actual).value.property)
    }

    @Test
    fun `missing optional string enum property without reference is parsed correctly`() {
        val actual = case.parse("test_optional_string_enum_property_without_link_missing_data.json")

        assertNull(assertIs<Entity.WithOptionalStringEnumProperty>(actual).value.property)
    }

    @Test
    fun `string optional enum property with override is parsed correctly`() {
        val actual = case.parse("test_optional_string_enum_property_with_override.json")

        assertOptionalStringEnumProperty(actual)
    }

    @Test
    fun `string optional enum property without template is parsed correctly`() {
        val actual = case.parse("test_optional_string_enum_property_not_templated.json")

        assertOptionalStringEnumProperty(actual)
    }
}
