package com.yandex.div.compose.patch

import com.yandex.div.model.Div
import com.yandex.div.model.DivCollectionItemBuilder
import com.yandex.div.test.model.container
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertSame

/**
 * A patch copies the owner of an item builder as a new model, and the copy keeps building the
 * same items.
 */
class DivPatchDataTest {

    @Test
    fun `copy for a patch keeps the container item builder`() {
        val builder = createBuilder()

        val copy = container(itemBuilder = builder).copyForPatch()

        assertSame(builder, (copy as Div.Container).value.itemBuilder)
    }

    @Test
    fun `copy for a patch keeps the gallery item builder`() {
        val builder = createBuilder()

        val copy = gallery(itemBuilder = builder).copyForPatch()

        assertSame(builder, (copy as Div.Gallery).value.itemBuilder)
    }

    @Test
    fun `copy for a patch keeps the pager item builder`() {
        val builder = createBuilder()

        val copy = pager(itemBuilder = builder).copyForPatch()

        assertSame(builder, (copy as Div.Pager).value.itemBuilder)
    }

    private fun createBuilder(): DivCollectionItemBuilder = itemBuilder(
        data = jsonArray(jsonObject()),
        prototypes = listOf(prototype(div = text(text = "item"))),
    )
}
