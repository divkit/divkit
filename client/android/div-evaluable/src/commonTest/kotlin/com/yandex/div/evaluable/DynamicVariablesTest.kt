package com.yandex.div.evaluable

import kotlin.test.Test
import kotlin.test.assertEquals

class DynamicVariablesTest {
    @Test
    fun `only the first argument of a variable getter is a dynamic name`() {
        val expression = Evaluable.prepare("@{getStringValue(pointer, 'default')}")

        assertEquals(listOf("pointer"), expression.dynamicVariables.map { it.toString() })
    }

    @Test
    fun `nested variable getters in the fallback still contribute their names`() {
        val expression = Evaluable.prepare(
            "@{getStringValue(pointer, getStringValue(alternative, 'default'))}"
        )

        val names = expression.dynamicVariables.map { it.toString() }
        assertEquals(setOf("pointer", "alternative"), names.toSet())
    }
}
