package com.yandex.div.compose.state

import com.yandex.div.compose.expressions.DivComposeExpressionResolver
import com.yandex.div.compose.variables.isStringVariable
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.DivState
import com.yandex.div.runtime.expression.evaluate

/**
 * Resolves the active [DivState.State] in order of priority:
 * 1. selection stored in [DivStateStorage] before variable binding
 * 2. [DivState.stateIdVariable]
 * 3. state currently rendered by the composition
 * 4. [DivState.defaultStateId]
 * 5. first item in [DivState.states]
 */
internal fun DivState.resolveActiveState(
    resolver: DivComposeExpressionResolver,
    stateStorage: DivStateStorage,
    parentPath: DivStatePath,
): DivState.State? = findState(resolveActiveStateId(resolver, stateStorage, parentPath))

internal fun DivState.resolveActiveStateId(
    resolver: DivComposeExpressionResolver,
    stateStorage: DivStateStorage,
    parentPath: DivStatePath,
): String? {
    return pathId?.let { stateStorage.getActiveState(parentPath, it) }
        ?: stateIdVariable?.let(resolver.variableSource::getMutableVariable)
            ?.takeIf { it.isStringVariable }
            ?.getValue()?.toString()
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
