package com.yandex.div.compose.state

import com.yandex.div.compose.variables.isStringVariable
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div2.DivState

/**
 * Resolves the active [DivState.State] using the same priority as [com.yandex.div.compose.views.state.DivStateView]:
 * 1. selection stored in [DivStateStorage] before variable binding
 * 2. [DivState.stateIdVariable]
 * 3. state currently rendered by the composition
 * 4. [DivState.defaultStateId]
 * 5. first item in [DivState.states]
 */
internal fun DivState.resolveActiveState(
    resolver: ExpressionResolver,
    stateStorage: DivStateStorage,
    parentPath: DivStatePath,
): DivState.State? = findState(resolveActiveStateId(resolver, stateStorage, parentPath))

internal fun DivState.resolveActiveStateId(
    resolver: ExpressionResolver,
    stateStorage: DivStateStorage,
    parentPath: DivStatePath,
): String? {
    return pathId?.let { stateStorage.getActiveState(parentPath, it) }
        ?: stateIdVariable?.let(resolver::getVariable)?.takeIf { it.isStringVariable }?.getValue()?.toString()
        ?: stateStorage.renderedStates[this, resolver]
        ?: defaultStateId?.evaluate(resolver)
}

internal fun DivState.findState(stateId: String?): DivState.State? {
    return stateId?.let { id -> states.find { it.stateId == id } }
        ?: states.firstOrNull()
}

/**
 * The id that addresses the element in state paths. The deprecated `div_id` has priority over `id`.
 */
internal val DivState.pathId: String? get() = divId ?: id
