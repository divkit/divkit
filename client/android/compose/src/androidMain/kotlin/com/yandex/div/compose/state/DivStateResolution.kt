package com.yandex.div.compose.state

import com.yandex.div.compose.expressions.DivComposeExpressionResolver
import com.yandex.div.compose.variables.isStringVariable
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.DivState
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.variable.Variable

/**
 * Resolves the active [DivState.State] using the same priority as [com.yandex.div.compose.views.state.DivStateView]:
 * 1. selection stored in [DivStateStorage] before variable binding
 * 2. state selected permanently, see [DivState.getPermanentStateId]; a state bound to a variable
 *    has it only until the variable takes it over, and only while the variable keeps its initial value
 * 3. [DivState.stateIdVariable]
 * 4. state currently rendered by the composition
 * 5. [DivState.defaultStateId]
 * 6. first item in [DivState.states]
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
    val variableStateId = stateIdVariable?.let(resolver.variableSource::getMutableVariable)
        ?.takeIf { it.isStringVariable }
        ?.getValue()?.toString()
    return pathId?.let { stateStorage.getActiveState(parentPath, it) }
        ?: getPermanentStateId(stateStorage, parentPath)
            ?.takeIf { variableStateId == null || variableStateId == initialVariableStateId(resolver) }
        ?: variableStateId
        ?: stateStorage.renderedStates[this, resolver]
        ?: defaultStateId?.evaluate(resolver)
}

/**
 * The value [DivState.stateIdVariable] was declared with. The permanent state is restored over the
 * variable only while the variable keeps this value: a changed variable holds a newer selection,
 * and a variable that outlives the view context keeps the selection itself.
 */
internal fun DivState.initialVariableStateId(resolver: DivComposeExpressionResolver): String? {
    val variable = stateIdVariable?.let(resolver.variableSource::getMutableVariable)
    return (variable as? Variable.StringVariable)?.defaultValue
}

/**
 * Returns the state selected by `set_state` with `temporary = false` before the view context was
 * created. A stored id that is no longer among [DivState.states] is ignored.
 */
internal fun DivState.getPermanentStateId(
    stateStorage: DivStateStorage,
    parentPath: DivStatePath,
): String? {
    val stateId = pathId?.let { stateStorage.getPermanentState(parentPath, it) }
    return stateId?.takeIf { states.any { state -> state.stateId == it } }
}

internal fun DivState.findState(stateId: String?): DivState.State? {
    return stateId?.let { id -> states.find { it.stateId == id } }
        ?: states.firstOrNull()
}

/**
 * The id that addresses the element in state paths. The deprecated `div_id` has priority over `id`.
 */
internal val DivState.pathId: String? get() = divId ?: id
