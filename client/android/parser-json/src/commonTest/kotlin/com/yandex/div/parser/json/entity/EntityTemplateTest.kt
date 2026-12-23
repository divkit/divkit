package com.yandex.div.parser.json.entity

import com.yandex.div.core.type.Url
import com.yandex.div.model.Entity
import com.yandex.div.model.EntityWithArrayOfEnums.Item
import com.yandex.div.parser.json.ParsingException
import com.yandex.div.parser.json.ParsingExceptionReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull

class EntityTemplateTest {
    private val defaults = entityTemplates("default_value")
    private val enums = entityTemplates("array_of_enums")

    @Test
    fun `defaults replace invalid values supplied directly`() {
        val actual = defaults.parse(
            "test_invalid_value_presented_directly.json",
            expectedErrors = 4,
        )

        assertDefaults(actual)
    }

    @Test
    fun `defaults replace invalid values supplied by reference`() {
        val actual = defaults.parse(
            "test_invalid_value_referenced_by_link.json",
            expectedErrors = 4,
        )

        assertDefaults(actual)
    }

    @Test
    fun `enum items retain their order in an array`() {
        val actual = enums.parse("simple.json")

        assertEquals(listOf(Item.FIRST, Item.SECOND), enumItems(actual))
    }

    @Test
    fun `enum items retain their order when the array comes from a template`() {
        val actual = enums.parse("simple_template.json")

        assertEquals(listOf(Item.FIRST, Item.SECOND), enumItems(actual))
    }

    @Test
    fun `duplicate enum items are preserved`() {
        val actual = enums.parse("recurring_items.json")

        assertEquals(listOf(Item.FIRST, Item.SECOND, Item.FIRST), enumItems(actual))
    }

    @Test
    fun `unknown enum items are skipped`() {
        val actual = enums.parse("invalid_item.json")

        assertEquals(listOf(Item.FIRST, Item.SECOND), enumItems(actual))
    }

    @Test
    fun `empty enum array is preserved and an error is logged`() {
        val actual = enums.parse("empty.json", expectedErrors = 1)

        assertEquals(emptyList(), enumItems(actual))
    }

    @Test
    fun `parsing fails when a string is supplied instead of an enum array`() {
        val error = assertFailsWith<ParsingException> {
            enums.parse("invalid_items_type.json")
        }

        assertEquals(ParsingExceptionReason.MISSING_VALUE, error.reason)
    }

    private fun enumItems(actual: Entity) =
        assertIs<Entity.WithArrayOfEnums>(actual).value.items

    private fun assertDefaults(actual: Entity) {
        val entity = assertIs<Entity.WithPropertyWithDefaultValue>(actual).value
        val nested = assertNotNull(entity.nested)
        assertEquals(0L, entity.int.evaluate())
        assertEquals(0L, nested.int.evaluate())
        assertEquals(Url.absolute("https://yandex.ru"), entity.url.evaluate())
        assertEquals(Url.absolute("https://yandex.ru"), nested.url.evaluate())
        assertEquals("Some text", nested.nonOptional.evaluate())
    }
}
