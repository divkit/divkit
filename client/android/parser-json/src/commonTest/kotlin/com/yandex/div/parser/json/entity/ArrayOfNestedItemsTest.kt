package com.yandex.div.parser.json.entity

import com.yandex.div.parser.json.ParsingException
import kotlin.test.Test
import kotlin.test.assertFailsWith

class ArrayOfNestedItemsTest {
    private val case = entityTemplates("array_of_nested_items")

    @Test
    fun `array of nested items is parsed correctly`() {
        val actual = case.parse("test_array_of_nested_items_without_templates.json")

        assertArrayOfNestedItems(actual)
    }

    @Test
    fun `array of nested item templates is parsed correctly`() {
        val actual = case.parse("test_array_of_nested_items_with_item_template.json")

        assertArrayOfNestedItems(actual)
    }

    @Test
    fun `referenced array of nested items is parsed correctly`() {
        val actual = case.parse("test_array_of_nested_items_with_link_for_items.json")

        assertArrayOfNestedItems(actual)
    }

    @Test
    fun `referenced array of nested item templates is parsed correctly`() {
        val actual = case.parse(
            "test_array_of_nested_items_with_link_for_items_with_item_template.json",
        )

        assertArrayOfNestedItems(actual)
    }

    @Test
    fun `when data for nested item property references is missing parsing fails`() {
        assertFailsWith<ParsingException> {
            case.parse("test_array_of_nested_items_with_item_template_without_data.json")
        }
    }

    @Test
    fun `when required property of nested item is missing parsing fails`() {
        assertFailsWith<ParsingException> {
            case.parse("test_array_of_nested_items_without_item_required_property.json")
        }
    }

    @Test
    fun `when required property of nested item template is missing parsing fails`() {
        assertFailsWith<ParsingException> {
            case.parse(
                "test_array_of_nested_items_with_item_template_without_item_required_property.json",
            )
        }
    }

    @Test
    fun `when referenced array contains nested items without required property parsing fails`() {
        assertFailsWith<ParsingException> {
            case.parse(
                "test_array_of_nested_items_with_link_for_items_without_item_required_property.json"
            )
        }
    }
}
