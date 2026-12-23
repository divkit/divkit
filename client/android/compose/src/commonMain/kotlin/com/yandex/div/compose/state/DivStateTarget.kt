package com.yandex.div.compose.state

import com.yandex.div.compose.context.DivViewContext
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.utils.children
import com.yandex.div.compose.utils.hasItemBuilder
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.Div
import com.yandex.div.model.DivState

/** A state element with the scope of its variables. */
internal class DivStateTarget(val state: DivState, val component: DivLocalComponent)

/**
 * Finds the state elements that the last pair of [path] addresses under [root], whose scope is
 * [rootComponent]. The pairs before the last one are followed whether or not their states are active.
 * The items of an `item_builder` are searched once they are built.
 */
internal fun DivViewContext.findStateTargets(
    path: DivStatePath,
    root: Div,
    rootComponent: DivLocalComponent,
): List<DivStateTarget> {
    var roots = listOf(root to rootComponent)
    val states = path.getStates()
    states.forEachIndexed { index, (divId, stateId) ->
        val targets = buildList {
            roots.forEach { (div, component) -> collectStateElements(div, divId, component, this) }
        }
        if (index == states.lastIndex) {
            return targets
        }
        roots = targets.mapNotNull { target ->
            target.state.states.find { it.stateId == stateId }?.div?.let { it to target.component }
        }
    }
    return emptyList()
}

private fun DivViewContext.collectStateElements(
    div: Div,
    divId: String,
    parentComponent: DivLocalComponent,
    result: MutableList<DivStateTarget>,
) {
    val ownComponent = getOwnComponent(div.value(), parentComponent)
    when {
        div is Div.State -> if (div.value.pathId == divId) {
            result += DivStateTarget(div.value, ownComponent)
        }
        div.hasItemBuilder() -> component.collectionItemScopeStorage.getItems(div.value(), ownComponent)
            .forEach { collectStateElements(it.div, divId, it.component, result) }
        else -> div.children().forEach { collectStateElements(it, divId, ownComponent, result) }
    }
}
