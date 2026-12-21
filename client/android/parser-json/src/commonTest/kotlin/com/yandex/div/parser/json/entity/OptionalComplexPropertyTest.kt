package com.yandex.div.parser.json.entity

import com.yandex.div.model.Entity
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNull

class OptionalComplexPropertyTest {
    private val case = entityTemplates("optional_complex_property")

    @Test
    fun `optional complex property with reference is parsed correctly`() {
        val actual = case.parse("test_optional_complex_property_with_link.json")

        assertOptionalComplexProperty(actual)
    }

    @Test
    fun `optional complex property without reference is parsed correctly`() {
        val actual = case.parse("test_optional_complex_property_without_link.json")

        assertOptionalComplexProperty(actual)
    }

    @Test
    fun `optional complex property with internal reference is parsed correctly`() {
        val actual = case.parse("test_optional_complex_property_with_internal_link.json")

        assertOptionalComplexProperty(actual)
    }

    @Test
    fun `when data for optional complex property with reference is missing entity created`() {
        val actual = case.parse("test_optional_complex_property_with_link_missing_data.json")

        assertNull(assertIs<Entity.WithOptionalComplexProperty>(actual).value.property)
    }

    @Test
    fun `when data for optional complex property without reference is missing entity created`() {
        val actual = case.parse(
            "test_optional_complex_property_without_link_missing_data.json",
            expectedErrors = 1,
        )

        assertNull(assertIs<Entity.WithOptionalComplexProperty>(actual).value.property)
    }

    @Test
    fun `when data for optional complex property with internal reference is missing entity created`(
    ) {
        val actual = case.parse(
            "test_optional_complex_property_with_internal_link_missing_data.json",
            expectedErrors = 1,
        )

        assertNull(assertIs<Entity.WithOptionalComplexProperty>(actual).value.property)
    }

    @Test
    fun `optional complex property without template is parsed correctly`() {
        val actual = case.parse("test_optional_complex_property_not_templated.json")

        assertOptionalComplexProperty(actual)
    }

    @Test
    fun `when optional complex property is invalid entity created`() {
        val actual = case.parse(
            "test_optional_invalid_complex_property_not_templated.json",
            expectedErrors = 1,
        )

        assertNull(assertIs<Entity.WithOptionalComplexProperty>(actual).value.property)
    }

    @Test
    fun `optional complex property uses the overridden internal reference`() {
        val actual = case.parse(
            "test_optional_complex_property_with_internal_link_override_in_template.json",
        )

        assertOptionalComplexProperty(actual)
    }

    @Test
    fun `optional complex property uses the reference overridden in a derived template`() {
        val actual = case.parse("test_optional_complex_property_with_override_in_template.json")

        assertOptionalComplexProperty(actual)
    }
}
