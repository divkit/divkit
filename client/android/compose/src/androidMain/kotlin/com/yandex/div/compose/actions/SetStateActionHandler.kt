package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.context.DivViewContextStorage
import com.yandex.div.compose.state.DivStateStorage
import com.yandex.div.compose.state.DivStateTarget
import com.yandex.div.compose.state.findStateTargets
import com.yandex.div.compose.tooltips.TooltipStateStorage
import com.yandex.div.compose.tooltips.tooltipStateNamespace
import com.yandex.div.compose.tooltips.tooltipSubstrateStateNamespace
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.core.state.PathFormatException
import com.yandex.div.model.DivActionSetState
import com.yandex.div.model.DivData
import com.yandex.div.runtime.action.DivUntypedAction
import com.yandex.div.runtime.expression.evaluate
import dev.zacsweers.metro.Inject

@Inject
internal actual class SetStateActionHandler(
    private val reporter: DivReporter,
    private val stateStorage: DivStateStorage,
    private val tooltipStateStorage: TooltipStateStorage,
    private val viewContextStorage: DivViewContextStorage,
    private val data: DivData,
) {

    actual fun handle(context: DivActionHandlingContext, action: DivActionSetState) {
        val resolver = context.expressionResolver
        setState(
            path = action.stateId.evaluate(resolver),
            temporary = action.temporary.evaluate(resolver),
        )
    }

    actual fun handle(action: DivUntypedAction.SetState) {
        setState(path = action.id, temporary = action.isTemporary)
    }

    private fun setState(path: String, temporary: Boolean) {
        // A path without the root state id addresses a state in a shown tooltip.
        if (path.split('/').size % 2 == 0) {
            setTooltipState(path, temporary)
            return
        }
        val statePath = parse(path) ?: return
        if (data.states.none { it.stateId == statePath.topLevelStateId }) {
            reporter.reportError("Root state with id '${statePath.topLevelStateId}' not found")
            return
        }
        if (!statePath.isRootPath() && statePath.hasEmptyStateId(path)) {
            return
        }
        stateStorage.setActiveState(statePath, temporary)
    }

    private fun setTooltipState(relativePath: String, temporary: Boolean) {
        val rootStateId = stateStorage.getActiveRootState(data.states)?.stateId ?: return
        val statePath = parse("$rootStateId/$relativePath") ?: return
        if (statePath.hasEmptyStateId(relativePath)) {
            return
        }
        val targets = findTooltipStateTargets(statePath)
        when (targets.size) {
            0 -> reporter.reportError("State '$relativePath' is not found in shown tooltips")
            1 -> targets.single().let { (tooltipPath, target) ->
                stateStorage.setActiveState(tooltipPath, target, temporary)
            }
            else -> reporter.reportError("State '$relativePath' is ambiguous in shown tooltips")
        }
    }

    /**
     * The states that [statePath] addresses in the content and the substrates of the shown
     * tooltips, each with its path in the namespace of the tree it belongs to.
     */
    private fun findTooltipStateTargets(statePath: DivStatePath): List<Pair<DivStatePath, DivStateTarget>> {
        val viewContext = viewContextStorage.get(data) ?: return emptyList()
        return tooltipStateStorage.shownTooltipIds().flatMap { id ->
            val anchor = tooltipStateStorage.getAnchor(id) ?: return@flatMap emptyList()
            val trees = listOfNotNull(
                anchor.tooltip.div to tooltipStateNamespace(id),
                anchor.tooltip.substrateDiv?.let { it to tooltipSubstrateStateNamespace(id) },
            )
            trees.flatMap { (div, namespace) ->
                val tooltipPath = statePath.withNamespace(namespace)
                viewContext.findStateTargets(statePath, div, anchor.localComponent).map { tooltipPath to it }
            }
        }
    }

    private fun DivStatePath.hasEmptyStateId(path: String): Boolean {
        if (lastStateId.isNullOrEmpty()) {
            reporter.reportError("Empty state id in set_state path: $path")
            return true
        }
        return false
    }

    private fun parse(path: String): DivStatePath? = try {
        DivStatePath.parse(path)
    } catch (_: PathFormatException) {
        reporter.reportError("Invalid set_state path: $path")
        null
    }
}
