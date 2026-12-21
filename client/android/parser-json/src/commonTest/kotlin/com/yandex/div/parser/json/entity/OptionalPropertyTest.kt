package com.yandex.div.parser.json.entity

import com.yandex.div.model.Entity
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNull

class OptionalPropertyTest {
    private val case = entityTemplates("optional_property")

    @Test
    fun `optional property with reference is parsed correctly`() {
        val actual = case.parse("test_optional_property_with_link.json")

        assertOptionalProperty(actual)
    }

    @Test
    fun `optional property without reference is parsed correctly`() {
        val actual = case.parse("test_optional_property_without_link.json")

        assertOptionalProperty(actual)
    }

    @Test
    fun `missing optional property with reference is parsed correctly`() {
        val actual = case.parse("test_optional_property_with_link_missing_data.json")

        assertNull(assertIs<Entity.WithOptionalProperty>(actual).value.property)
    }

    @Test
    fun `missing optional property without reference is parsed correctly`() {
        val actual = case.parse("test_optional_property_without_link_missing_data.json")

        assertNull(assertIs<Entity.WithOptionalProperty>(actual).value.property)
    }

    @Test
    fun `optional property with override is parsed correctly`() {
        val actual = case.parse("test_optional_property_with_override.json")

        assertOptionalProperty(actual)
    }

    @Test
    fun `optional property without template is parsed correctly`() {
        val actual = case.parse("test_optional_property_not_templated.json")

        assertOptionalProperty(actual)
    }

    @Test
    fun `optional property uses the reference overridden in a derived template`() {
        val actual = case.parse("test_optional_property_with_override_in_template.json")

        assertOptionalProperty(actual)
    }
}
