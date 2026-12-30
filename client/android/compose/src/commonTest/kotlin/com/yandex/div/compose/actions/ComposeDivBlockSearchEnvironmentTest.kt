package com.yandex.div.compose.actions

import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.collection.CollectionItem
import com.yandex.div.compose.collection.SelectedCollectionItem
import com.yandex.div.compose.context.DivViewContext
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.model.Div
import com.yandex.div.runtime.action.DivBlockLocator
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ComposeDivBlockSearchEnvironmentTest : ComposeTestBase() {
    private val divContext = createDivContext(divConfiguration { reporter = TestReporter() })

    @Test
    fun `active state paths distinguish repeated collection items by their tree position`() {
        val switch = state(
            id = "switch",
            states = listOf(state(stateId = "active", div = text(text = "Target"))),
        )
        val item = container(id = "item", items = listOf(switch))
        val collection = container(
            itemBuilder = itemBuilder(
                data = jsonArray(jsonObject(), jsonObject()),
                prototypes = listOf(prototype(item)),
            ),
        )
        val view = divContext.getViewContext(data(collection))
        view.selectItems(collection)
        val environment = view.environment()
        val root = requireNotNull(environment.rootBlock())

        environment.findDescendants(root)

        val paths = environment.activeStatesPaths().map { it.fullPath }.toSet()
        assertEquals(setOf("0/item#0/switch#0/active", "0/item#1/switch#0/active"), paths)
    }

    @Test
    fun `integer state variable leaves the default branch active`() {
        val defaultTarget = text(id = "target", text = "Visible")
        val switch = state(
            id = "switch",
            defaultStateId = constant("visible"),
            stateIdVariable = "selected",
            states = listOf(
                state(stateId = "1", div = text(id = "target", text = "Hidden")),
                state(stateId = "visible", div = defaultTarget),
            ),
        )
        val card = data(switch, variables = listOf(variable("selected", 1L)))
        val view = divContext.getViewContext(card)
        val locator = DivBlockLocator(view.environment())
        val resolver = view.rootLocalComponent.expressionResolver

        val result = locator.findTarget("target", null, resolver, { true })

        assertSame(defaultTarget, result.getOrThrow().div)
    }

    @Test
    fun `anonymous builder item selects nearest target despite a matching index in another branch`() {
        val source = text(text = "Source")
        val collection = container(
            itemBuilder = itemBuilder(
                data = jsonArray(jsonObject()),
                prototypes = listOf(prototype(source)),
            ),
        )
        val nearest = text(id = "target", text = "Near")
        val foreign = text(id = "target", text = "Far")
        val nearBranch = container(id = "A", items = listOf(collection, nearest))
        val farBranch = container(id = "B", items = listOf(container(items = listOf(foreign))))
        val view = divContext.getViewContext(data(container(items = listOf(nearBranch, farBranch))))
        val resolver = view.selectItems(collection).single().component.expressionResolver
        val locator = DivBlockLocator(view.environment())

        val result = locator.findTarget("target", null, resolver, { true })

        assertSame(nearest, result.getOrThrow().div)
    }

    private fun DivViewContext.environment() = ComposeDivBlockSearchEnvironment(
        state = activeRootState,
        rootComponent = component.rootLocalComponent,
        localComponents = component.localComponentStorage,
        collectionItems = component.collectionItemScopeStorage,
        stateStorage = component.stateStorage,
        tooltipStateStorage = component.tooltipStateStorage,
    )

    private fun DivViewContext.selectItems(owner: Div.Container): List<CollectionItem> {
        val builder = requireNotNull(owner.value.itemBuilder)
        val storage = component.collectionItemScopeStorage
        val elements = builder.data.evaluate(rootLocalComponent.expressionResolver)
        val items = List(elements.length()) { index ->
            storage.getOrCreateItem(
                owner = owner.value,
                parent = rootLocalComponent,
                item = SelectedCollectionItem(
                    prototype = builder.prototypes.single(),
                    id = null,
                    elementKey = "{}:$index",
                    constants = emptyMap(),
                ),
                duplicateIndex = null,
                viewContext = this,
            )
        }
        storage.setSelectedItems(owner.value, rootLocalComponent, items)
        return items
    }
}
