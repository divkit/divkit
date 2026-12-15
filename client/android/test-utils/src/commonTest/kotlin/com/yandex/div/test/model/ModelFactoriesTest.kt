package com.yandex.div.test.model

import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.model.DivTransitionSelector
import com.yandex.div.model.DivTypedValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

class ModelFactoriesTest {
    @Test
    fun buildsCardFromNestedFactories() {
        val title = text(text = expression("@{title}"))
        val root = container("root", title, separator())
        val card = data(root, variables = listOf(variable("title", "Hello")))

        assertSame(root, card.states.single().div)
        assertEquals(0L, card.states.single().stateId)
        assertEquals(DivTransitionSelector.NONE, card.transitionAnimationSelector.rawValue)
        assertSame(title, root.value.items?.first())
        assertEquals("@{title}", title.value.text.rawValue)
        assertEquals(Color.rgb(0, 0, 0), title.value.textColor.rawValue)
    }

    @Test
    fun distinguishesEmptyChildrenFromAbsentChildren() {
        assertEquals(emptyList(), container().value.items)
        assertNull(container(items = null).value.items)
    }

    @Test
    fun preservesRelativeUrlsAndPackedColors() {
        val url = "images/icon%20red.svg"
        assertEquals(Url.createUnchecked(url), image(imageUrl = url).value.imageUrl?.rawValue)
        val typed = assertIs<DivTypedValue.Color>(typedColorValue(0x80123456))
        assertEquals(Color.argb(128, 18, 52, 86), typed.value.value.rawValue)
    }

    @Test
    fun passesNestedJsonToActionPayload() {
        val payload = jsonObject("items" to jsonArray(jsonObject("id" to "first")))
        val result = action(payload = payload).payload
        assertEquals("first", result?.getArray("items")?.getObject(0)?.getString("id"))
    }
}
