package com.yandex.div.model.expression

import com.yandex.div.model.value.alwaysValidList
import kotlin.test.Test
import kotlin.test.assertEquals

class MutableExpressionListTest {

    @Test
    fun `source items remain unchanged when input list is modified`() {
        val items = mutableListOf(Expression.constant("original"))
        val expression = MutableExpressionList("items", items, alwaysValidList())

        items.clear()

        assertEquals(listOf(Expression.constant("original")), expression.getRawExpressions())
    }

    @Test
    fun `serialization retains escaped string source`() {
        val expression = MutableExpressionList(
            key = "items",
            expressions = listOf(StringConstantExpression("\\@{literal}")),
            validator = alwaysValidList(),
        )

        assertEquals("\\@{literal}", expression.getRawExpressions().single().rawValue)
    }
}
