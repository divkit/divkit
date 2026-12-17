package com.yandex.div.compose.actions

import com.yandex.div.compose.collection.CollectionItemScopeStorage
import com.yandex.div.compose.context.DivLocalComponentStorage
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.declaresLocalScope
import com.yandex.div.compose.state.DivStateStorage
import com.yandex.div.compose.state.findState
import com.yandex.div.compose.state.pathId
import com.yandex.div.compose.state.resolveActiveState
import com.yandex.div.compose.tooltips.TooltipStateStorage
import com.yandex.div.compose.tooltips.tooltipStateNamespace
import com.yandex.div.compose.tooltips.tooltipSubstrateStateNamespace
import com.yandex.div.compose.utils.children
import com.yandex.div.compose.utils.hasItemBuilder
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.Div
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivData
import com.yandex.div.model.DivVisibility
import com.yandex.div.runtime.action.DivBlock
import com.yandex.div.runtime.action.DivBlockSearchEnvironment
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.expression.evaluate

/** Supplies Compose scopes and state paths to the model target locator. */
internal class ComposeDivBlockSearchEnvironment(
    private val state: DivData.State?,
    private val rootComponent: Lazy<DivLocalComponent>,
    private val localComponents: DivLocalComponentStorage,
    private val collectionItems: CollectionItemScopeStorage,
    private val stateStorage: DivStateStorage,
    private val tooltipStateStorage: TooltipStateStorage,
    private val useRenderedStates: Boolean = false,
    private val actionOwner: DivBase? = null,
    private val actionNamespace: String? = null,
) : DivBlockSearchEnvironment {
    private val components = mutableMapOf<DivBlock, DivLocalComponent>()
    private val resolverPaths = mutableMapOf<ExpressionResolver, MutableList<DivStatePath>>()
    private val actionOwnerPaths = mutableMapOf<ExpressionResolver, MutableList<DivStatePath>>()
    private val activePaths = mutableSetOf<DivStatePath>()

    override fun rootBlock(): DivBlock? {
        val currentState = state ?: return null
        val root = currentState.div
        val path = DivStatePath.fromState(currentState.stateId)
        return createBlock(root, rootComponent.value, path)
    }

    override fun findDescendants(root: DivBlock): Iterable<DivBlock> {
        val component = components[root] ?: return emptyList()
        val blocks = mutableListOf<DivBlock>()
        visit(root, component, blocks)
        return blocks
    }

    override fun activeStatesPaths(): Set<DivStatePath> = activePaths

    override fun findPathsFor(resolver: ExpressionResolver): Collection<DivStatePath> =
        actionOwnerPaths[resolver] ?: resolverPaths[resolver].orEmpty()

    override fun itemBuilderSegment(resolver: ExpressionResolver): String? = null

    private fun visit(
        block: DivBlock,
        component: DivLocalComponent,
        blocks: MutableList<DivBlock>,
        tooltip: TooltipTree? = null,
    ) {
        if (block.div.value().visibility.evaluate(block.expressionResolver) == DivVisibility.GONE) {
            return
        }
        blocks.add(block)
        val div = block.div
        visitShownTooltips(block, component, blocks)
        if (div is Div.State) {
            visitActiveState(div, block.path, component, blocks, tooltip)
        } else if (div.hasItemBuilder()) {
            visitBuiltItems(div, block.path, component, blocks, tooltip)
        } else {
            div.children().forEachIndexed { index, child ->
                val childPath = block.path.appendDiv(child.pathSegment(index))
                visitChild(child, childPath, component, blocks, tooltip)
            }
        }
    }

    private fun visitShownTooltips(
        block: DivBlock,
        component: DivLocalComponent,
        blocks: MutableList<DivBlock>,
    ) {
        val tooltips = block.div.value().tooltips ?: return
        for (tooltip in tooltips) {
            val anchor = tooltipStateStorage.getAnchor(tooltip.id)
            val isAnchor = anchor != null && anchor.tooltip === tooltip &&
                anchor.localComponent === component
            if (!isAnchor || !tooltipStateStorage.isShown(tooltip.id)) {
                continue
            }
            val namespace = tooltipStateNamespace(tooltip.id)
            val path = block.path.appendDiv(namespace)
            val anchorStateCount = block.path.getStates().size
            val anchorStates = activePaths.filter { it.containsStateOf(block.path) }
            // The popup has its own namespace, and its anchor is already in these active states.
            activePaths.addAll(anchorStates.map { it.withNamespace(namespace) })
            val content = TooltipTree(namespace, anchorStateCount)
            visitChild(tooltip.div, path.appendDiv("content").withNamespace(namespace), component, blocks, content)
            tooltip.substrateDiv?.let {
                val substrateNamespace = tooltipSubstrateStateNamespace(tooltip.id)
                activePaths.addAll(anchorStates.map { statePath -> statePath.withNamespace(substrateNamespace) })
                val substrate = TooltipTree(substrateNamespace, anchorStateCount)
                val substratePath = path.appendDiv("substrate").withNamespace(substrateNamespace)
                visitChild(it, substratePath, component, blocks, substrate)
            }
        }
    }

    private fun visitBuiltItems(
        div: Div,
        path: DivStatePath,
        component: DivLocalComponent,
        blocks: MutableList<DivBlock>,
        tooltip: TooltipTree?,
    ) {
        collectionItems.getItems(div.value(), component).forEachIndexed { index, item ->
            val segment = item.div.pathSegment(index)
            visitChild(
                div = item.div,
                path = path.appendDiv(segment),
                parent = item.component,
                blocks = blocks,
                tooltip = tooltip,
            )
        }
    }

    private fun visitActiveState(
        div: Div.State,
        path: DivStatePath,
        component: DivLocalComponent,
        blocks: MutableList<DivBlock>,
        tooltip: TooltipTree?,
    ) {
        val state = div.value
        // Popup content starts at the root state path in composition, in the namespace of its
        // tree. Scope lookup also keeps the anchor's path so that nearby targets in repeated
        // items are preferred.
        val pathInComposition = if (tooltip == null) {
            path
        } else {
            DivStatePath(
                topLevelStateId = path.topLevelStateId,
                states = path.getStates().drop(tooltip.anchorStateCount),
            ).withNamespace(tooltip.stateNamespace)
        }
        val resolver = component.expressionResolver
        val renderedStateId = stateStorage.renderedStates[state, resolver].takeIf { useRenderedStates }
        val selectedState = renderedStateId?.let(state::findState)
            ?: state.resolveActiveState(resolver, stateStorage, pathInComposition)
            ?: return
        val child = selectedState.div ?: return
        val childPath = path.append(state.pathId.orEmpty(), selectedState.stateId, selectedState.stateId)
        activePaths.add(childPath)
        visitChild(child, childPath, component, blocks, tooltip)
    }

    private fun visitChild(
        div: Div,
        path: DivStatePath,
        parent: DivLocalComponent,
        blocks: MutableList<DivBlock>,
        tooltip: TooltipTree?,
    ) {
        val block = createBlock(div, parent, path) ?: return
        visit(block, components.getValue(block), blocks, tooltip)
    }

    private fun createBlock(
        div: Div,
        parent: DivLocalComponent,
        path: DivStatePath,
    ): DivBlock? {
        val component = if (div.value().declaresLocalScope) {
            localComponents.get(div.value()) ?: return null
        } else {
            parent
        }
        val resolver = component.expressionResolver
        val block = DivBlock(div, resolver, resolver.variableSource, path)
        components[block] = component
        resolverPaths.getOrPut(resolver) { mutableListOf() }.add(path)
        if (div.value() === actionOwner && path.namespace == actionNamespace) {
            actionOwnerPaths.getOrPut(resolver) { mutableListOf() }.add(path)
        }
        return block
    }
}

/**
 * The content or the substrate of a shown tooltip that is being visited, with the namespace of its
 * states and the number of states on its anchor's path.
 */
private class TooltipTree(val stateNamespace: String, val anchorStateCount: Int)

private fun Div.pathSegment(index: Int): String = "${value().id.orEmpty()}#$index"
