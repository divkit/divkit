package com.yandex.div.parser.json.entity

import com.yandex.div.parser.json.ParsingException
import kotlin.test.Test
import kotlin.test.assertFailsWith

class ArrayWithTransformTest {
    private val case = entityTemplates("array_with_transform")

    @Test
    fun `invalid item with transform skipped`() {
        val actual = case.parse(
            "test_array_with_transform_not_templated_one_invalid_item.json",
            expectedErrors = 1,
        )

        assertArrayWithTransform(actual)
    }

    @Test
    fun `invalid templated item with transform skipped`() {
        val actual = case.parse(
            "test_array_with_transform_one_invalid_item.json",
            expectedErrors = 1,
        )

        assertArrayWithTransform(actual)
    }

    @Test
    fun `array parsing failed when all items is invalid`() {
        assertFailsWith<ParsingException> {
            case.parse("test_array_with_transform_not_templated_invalid_items.json")
        }
    }

    @Test
    fun `array parsing failed when all templated items is invalid`() {
        assertFailsWith<ParsingException> {
            case.parse("test_array_with_transform_invalid_items.json")
        }
    }
}
