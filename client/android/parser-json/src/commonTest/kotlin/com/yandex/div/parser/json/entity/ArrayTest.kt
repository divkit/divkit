package com.yandex.div.parser.json.entity

import com.yandex.div.parser.json.ParsingException
import com.yandex.div.parser.json.ParsingExceptionReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ArrayTest {
    private val case = entityTemplates("array")

    @Test
    fun `when array is defined by link it is parsed correctly`() {
        val actual = case.parse("test_array_with_link.json")

        assertArray(actual)
    }

    @Test
    fun `when array does not contain link it is parsed correctly`() {
        val actual = case.parse("test_array_without_link.json")

        assertArray(actual)
    }

    @Test
    fun `when array contains elements defined by links it is parsed correctly`() {
        val actual = case.parse("test_array_with_internal_links.json")

        assertArray(actual)
    }

    @Test
    fun `when array contains links inside elements it is parsed correctly`() {
        val actual = case.parse("test_array_with_complex_items_with_internal_links.json")

        assertArray(actual)
    }

    @Test
    fun `array has minItems 1 and empty array received`() {
        assertFailsWith<ParsingException> {
            case.parse("test_array_empty.json")
        }
    }

    @Test
    fun `when array has all items invalid in template parsing fails`() {
        assertFailsWith<ParsingException> {
            case.parse("test_array_invalid_items.json")
        }
    }

    @Test
    fun `when array has all items invalid in data parsing fails`() {
        assertFailsWith<ParsingException> {
            case.parse("test_array_invalid_items_in_data.json")
        }
    }

    @Test
    fun `when data is missing parsing fails`() {
        assertFailsWith<ParsingException> {
            case.parse("test_array_invalid_items_in_data.json")
        }
    }

    @Test
    fun `when array has some invalid items they are skipped`() {
        val actual = case.parse("test_array_one_invalid_item.json", expectedErrors = 1)

        assertArray(actual)
    }

    @Test
    fun `when array has some invalid links they are skipped`() {
        val actual = case.parse("test_array_missing_one_link.json", expectedErrors = 1)

        assertArray(actual)
    }

    @Test
    fun `when array is not templated parsing succeeds`() {
        val actual = case.parse("test_array_not_templated.json")

        assertArray(actual)
    }

    @Test
    fun `when array has heterogeneous items parsing succeeds`() {
        val actual = case.parse("test_array_with_heterogeneous_items.json")

        assertHeterogeneousArray(actual)
    }

    @Test
    fun `when array has heterogeneous items with internal links parsing succeeds`() {
        val actual = case.parse("test_array_with_heterogeneous_items_with_internal_links.json")

        assertHeterogeneousArray(actual)
    }

    @Test
    fun `when array has nested array parsing succeeds`() {
        val actual = case.parse("test_array_nested.json")

        assertNestedArray(actual)
    }

    @Test
    fun `when array has nested array with links inside parsing succeeds`() {
        val actual = case.parse("test_array_nested_with_internal_link.json")

        assertNestedArray(actual)
    }

    @Test
    fun `when array has nested templated array parsing succeeds`() {
        val actual = case.parse("test_array_nested_with_internal_link.json")

        assertNestedArray(actual)
    }

    @Test
    fun `parsing fails when data for all array item references is missing`() {
        val error = assertFailsWith<ParsingException> {
            case.parse("test_array_missing_data.json")
        }

        assertEquals(ParsingExceptionReason.INVALID_VALUE, error.reason)
    }

    @Test
    fun `nested arrays and their items are resolved from templates`() {
        val actual = case.parse("test_array_with_nested_templated_array.json")

        assertNestedArray(actual)
    }

    @Test
    fun `parsing fails when array items link to an internal template reference`() {
        val error = assertFailsWith<ParsingException> {
            case.parse("test_array_with_link_to_internal_link.json")
        }

        assertEquals(ParsingExceptionReason.INVALID_VALUE, error.reason)
    }

    @Test
    fun `array items use overridden references for nested values`() {
        val actual = case.parse("test_array_with_override_in_items.json")

        assertArray(actual)
    }

    @Test
    fun `array uses the reference overridden in a derived template`() {
        val actual = case.parse("test_array_with_override_in_template.json")

        assertArray(actual)
    }

    @Test
    fun `array items are resolved from a shared template`() {
        val actual = case.parse("test_array_with_templated_items.json")

        assertArray(actual)
    }
}
