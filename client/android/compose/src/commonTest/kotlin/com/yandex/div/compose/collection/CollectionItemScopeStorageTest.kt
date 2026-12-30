package com.yandex.div.compose.collection

import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.compose.patch.copyForPatch
import com.yandex.div.model.Div
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivCollectionItemBuilder
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

/**
 * The storage keeps the scopes of built items per owner instance, whatever element owns the
 * builder, and releases them together with the scopes of the owners built inside them.
 */
abstract class CollectionItemScopeStorageTest(
    private val createOwner: (DivCollectionItemBuilder) -> Div,
    private val createNestedOwner: (DivCollectionItemBuilder) -> Div,
) : ComposeTestBase() {

    class Container : CollectionItemScopeStorageTest(
        createOwner = { container(itemBuilder = it) },
        createNestedOwner = { gallery(itemBuilder = it) },
    )

    class Gallery : CollectionItemScopeStorageTest(
        createOwner = { gallery(itemBuilder = it) },
        createNestedOwner = { pager(itemBuilder = it) },
    )

    class Pager : CollectionItemScopeStorageTest(
        createOwner = { pager(itemBuilder = it) },
        createNestedOwner = { container(itemBuilder = it) },
    )

    private val divContext = createDivContext(divConfiguration { reporter = TestReporter() })
    private val viewContext = divContext.getViewContext(data(text(text = "card")))
    private val storage = viewContext.component.collectionItemScopeStorage
    private val parent = viewContext.rootLocalComponent

    @Test
    fun `an item keeps its scope for the same key`() {
        val builder = leafBuilder()
        val owner = createOwner(builder).value()
        val item = storage.getOrCreateItem(owner, builder)

        assertSame(item, storage.getOrCreateItem(owner, builder))
    }

    @Test
    fun `replacing one item at the same size releases only the old scope`() {
        val builder = leafBuilder()
        val owner = createOwner(builder).value()
        val first = storage.getOrCreateItem(owner, builder, id = "first")
        val second = storage.getOrCreateItem(owner, builder, id = "second")
        storage.retainItems(owner, parent, listOf(first, second))

        val replacement = storage.getOrCreateItem(owner, builder, id = "third")
        val released = storage.retainItems(owner, parent, listOf(first, replacement))

        assertEquals(setOf(second.div.value()), released)
        assertSame(first, storage.getOrCreateItem(owner, builder, id = "first"))
        assertSame(replacement, storage.getOrCreateItem(owner, builder, id = "third"))
    }

    @Test
    fun `owners sharing a builder keep separate scopes`() {
        val builder = leafBuilder()
        val item = storage.getOrCreateItem(createOwner(builder).value(), builder)

        assertNotSame(item, storage.getOrCreateItem(createOwner(builder).value(), builder))
    }

    @Test
    fun `retainItems releases the removed items with the scopes of the owners inside them`() {
        val nestedBuilder = leafBuilder()
        val builder = ownerBuilder(createNestedOwner(nestedBuilder))
        val owner = createOwner(builder).value()
        val item = storage.getOrCreateItem(owner, builder)
        val nestedOwner = item.div.value()
        val nestedItem = storage.getOrCreateItem(nestedOwner, nestedBuilder, item.component)

        val released = storage.retainItems(owner, parent, emptyList())

        assertEquals(setOf(nestedOwner, nestedItem.div.value()), released)
        assertNotSame(item, storage.getOrCreateItem(owner, builder))
        assertNotSame(
            nestedItem,
            storage.getOrCreateItem(nestedOwner, nestedBuilder, item.component)
        )
    }

    @Test
    fun `alias keeps the item scopes for a copy of the owner`() {
        val builder = leafBuilder()
        val owner = createOwner(builder)
        val item = storage.getOrCreateItem(owner.value(), builder)
        val copy = owner.copyForPatch().value()

        storage.alias(owner.value(), copy)

        assertSame(item, storage.getOrCreateItem(copy, builder))
    }

    @Test
    fun `retain keeps the scopes of a retained owner and adds the divs it generated`() {
        val nestedBuilder = leafBuilder()
        val builder = ownerBuilder(createNestedOwner(nestedBuilder))
        val owner = createOwner(builder).value()
        val item = storage.getOrCreateItem(owner, builder)
        val nestedOwner = item.div.value()
        val nestedItem = storage.getOrCreateItem(nestedOwner, nestedBuilder, item.component)
        val divs = mutableSetOf(owner)

        storage.retain(divs)

        assertEquals(setOf(owner, nestedOwner, nestedItem.div.value()), divs)
        assertSame(item, storage.getOrCreateItem(owner, builder))
        assertSame(nestedItem, storage.getOrCreateItem(nestedOwner, nestedBuilder, item.component))
    }

    @Test
    fun `retain releases the scopes of an owner that is not retained`() {
        val builder = leafBuilder()
        val owner = createOwner(builder).value()
        val item = storage.getOrCreateItem(owner, builder)

        storage.retain(mutableSetOf())

        assertNotSame(item, storage.getOrCreateItem(owner, builder))
    }

    private fun CollectionItemScopeStorage.getOrCreateItem(
        owner: DivBase,
        builder: DivCollectionItemBuilder,
        parent: DivLocalComponent = this@CollectionItemScopeStorageTest.parent,
        id: String? = null,
    ): CollectionItem = getOrCreateItem(
        owner = owner,
        parent = parent,
        item = SelectedCollectionItem(
            prototype = builder.prototypes.single(),
            id = id,
            elementKey = "{}:0",
            constants = emptyMap(),
        ),
        duplicateIndex = null,
        viewContext = viewContext,
    )

    private fun leafBuilder(): DivCollectionItemBuilder = ownerBuilder(text(text = "item"))

    private fun ownerBuilder(div: Div): DivCollectionItemBuilder = itemBuilder(
        data = jsonArray(jsonObject()),
        prototypes = listOf(prototype(div = div)),
    )
}
