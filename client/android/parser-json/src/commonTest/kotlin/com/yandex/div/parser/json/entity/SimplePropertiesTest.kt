package com.yandex.div.parser.json.entity

import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SimplePropertiesTest {
    private val case = EntityTemplateTestCase("simple_properties") {
        entityWithSimplePropertiesJsonEntityParser.value
    }

    @Test
    fun `boolean as int`() {
        val actual = case.parse("boolean_as_int.json")

        assertTrue(assertNotNull(actual.boolean).evaluate())
    }

    @Test
    fun `boolean_int as boolean`() {
        val actual = case.parse("boolean_int_as_boolean.json")

        assertTrue(assertNotNull(actual.booleanInt).evaluate())
    }

    @Test
    fun `boolean_int as int`() {
        val actual = case.parse("boolean_int_as_int.json")

        assertTrue(assertNotNull(actual.booleanInt).evaluate())
    }
}
