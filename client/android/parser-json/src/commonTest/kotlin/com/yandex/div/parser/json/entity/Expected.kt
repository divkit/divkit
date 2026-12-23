package com.yandex.div.parser.json.entity

import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.model.Entity
import com.yandex.div.model.EntityWithOptionalStringEnumProperty
import com.yandex.div.model.EntityWithStringEnumProperty
import com.yandex.div.model.expression.ConstantExpressionList
import com.yandex.div.model.expression.Expression
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

internal fun assertRequiredProperty(actual: Entity) {
    val entity = assertIs<Entity.WithRequiredProperty>(actual).value
    assertEquals(Expression.constant("Some text"), entity.property)
}

internal fun assertStringEnumProperty(actual: Entity) {
    val entity = assertIs<Entity.WithStringEnumProperty>(actual).value
    assertEquals(Expression.constant(EntityWithStringEnumProperty.Property.SECOND), entity.property)
}

internal fun assertComplexProperty(actual: Entity) {
    val entity = assertIs<Entity.WithComplexProperty>(actual).value
    assertEquals(Expression.constant(Url.absolute("https://ya.ru")), entity.property.value)
}

internal fun assertOptionalProperty(actual: Entity) {
    val entity = assertIs<Entity.WithOptionalProperty>(actual).value
    assertEquals(Expression.constant("Some text"), entity.property)
}

internal fun assertOptionalStringEnumProperty(actual: Entity) {
    val entity = assertIs<Entity.WithOptionalStringEnumProperty>(actual).value
    val expected = EntityWithOptionalStringEnumProperty.Property.SECOND
    assertEquals(Expression.constant(expected), entity.property)
}

internal fun assertOptionalComplexProperty(actual: Entity) {
    val entity = assertIs<Entity.WithOptionalComplexProperty>(actual).value
    val property = assertNotNull(entity.property)
    assertEquals(Expression.constant(Url.absolute("https://ya.ru")), property.value)
}

internal fun assertArray(actual: Entity) {
    val items = assertIs<Entity.WithArray>(actual).value.array
    assertEquals(2, items.size)
    items.forEach(::assertComplexProperty)
}

internal fun assertHeterogeneousArray(actual: Entity) {
    val items = assertIs<Entity.WithArray>(actual).value.array
    assertEquals(3, items.size)
    assertComplexProperty(items[0])
    assertRequiredProperty(items[1])
    assertStringEnumProperty(items[2])
}

internal fun assertNestedArray(actual: Entity) {
    val items = assertIs<Entity.WithArray>(actual).value.array
    assertEquals(1, items.size)
    assertArray(items.single())
}

internal fun assertArrayWithTransform(actual: Entity) {
    val entity = assertIs<Entity.WithArrayWithTransform>(actual).value
    val colors = listOf(Color.parse("#FF00FF00"), Color.parse("#AAFF0000"))
    assertEquals(ConstantExpressionList(colors), entity.array)
}

internal fun assertArrayOfNestedItems(actual: Entity) {
    val items = assertIs<Entity.WithArrayOfNestedItems>(actual).value.items
    assertEquals(2, items.size)
    for (item in items) {
        assertComplexProperty(item.entity)
        assertEquals(Expression.constant("Some text"), item.property)
    }
}
