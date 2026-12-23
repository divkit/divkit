package com.yandex.div.compose.state

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.yandex.div.compose.context.DivViewContextStorage
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.variables.isStringVariable
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.DivData
import com.yandex.div.model.DivState
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.variable.VariableMutationException
import dev.zacsweers.metro.Inject

@DivViewScope
@Inject
internal class DivStateStorage(
    private val data: DivData,
    private val viewContextStorage: DivViewContextStorage,
) {
    private var activeRootStateId: Long? by mutableStateOf(null)
    private val activeStates = mutableStateMapOf<String, String>()
    private val swipeOutStates = mutableMapOf<Long, SwipeOutState>()
    private val variableSetters = mutableMapOf<String, (String) -> Unit>()
    val renderedStates = RenderedStates()

    fun getActiveRootState(states: List<DivData.State>): DivData.State? {
        return states.find { it.stateId == activeRootStateId } ?: states.firstOrNull()
    }

    fun getActiveState(parentPath: DivStatePath, divId: String): String? {
        return activeStates[storageKey(parentPath, divId)]
    }

    /**
     * Switches the root state and the last state of [divStatePath]. The pairs before the last one
     * only address its parent and are not switched, even when they name an inactive state.
     */
    fun setActiveState(divStatePath: DivStatePath) {
        val viewContext = viewContextStorage.get(data)
        val rootDiv = viewContext?.component?.states?.value
            ?.find { it.stateId == divStatePath.topLevelStateId }?.div
        val target = rootDiv?.let {
            viewContext.findStateTargets(divStatePath, it, viewContext.rootLocalComponent).firstOrNull()
        }
        setActiveState(divStatePath, target)
        activeRootStateId = divStatePath.topLevelStateId
    }

    /**
     * Switches the last state of [divStatePath], which is the element [target] when it is known.
     * A path with a namespace addresses a state outside the card, in the content of a tooltip.
     */
    fun setActiveState(divStatePath: DivStatePath, target: DivStateTarget?) {
        val states = divStatePath.getStates()
        val (divId, stateId) = states.lastOrNull() ?: return
        var parentPath = DivStatePath.fromState(divStatePath.topLevelStateId)
        divStatePath.namespace?.let { parentPath = parentPath.withNamespace(it) }
        states.dropLast(1).forEach { (parentDivId, parentStateId) ->
            parentPath = parentPath.append(parentDivId, parentStateId, parentStateId)
        }
        applyState(parentPath, divId, stateId, target)
    }

    private fun applyState(
        parentPath: DivStatePath,
        divId: String,
        stateId: String,
        target: DivStateTarget?,
    ) {
        val key = storageKey(parentPath, divId)
        val setter = variableSetters[key]
        val variableName = target?.state?.stateIdVariable
        if (setter != null) {
            activeStates.remove(key)
            setter(stateId)
        } else if (variableName != null) {
            activeStates.remove(key)
            setStateVariable(target.component, variableName, stateId)
        } else {
            activeStates[key] = stateId
        }
    }

    private fun setStateVariable(component: DivLocalComponent, name: String, stateId: String) {
        val variable = component.expressionResolver.variableSource.getMutableVariable(name)
        if (variable == null) {
            component.reporter.reportError("Unknown variable: $name")
            return
        }
        if (!variable.isStringVariable) {
            component.reporter.reportError("variable [$name] is not a string variable")
            return
        }
        try {
            variable.setValueDirectly(stateId)
        } catch (e: VariableMutationException) {
            component.reporter.reportError(e)
        }
    }

    fun getSwipeOutState(
        compositionKey: Long,
        state: DivState.State,
    ): MutableState<Boolean>? {
        if (state.swipeOutActions.isNullOrEmpty()) {
            swipeOutStates.remove(compositionKey)
            return null
        }

        val previous = swipeOutStates[compositionKey]
        if (previous?.stateId == state.stateId) {
            return previous.isDismissed
        }

        val isDismissed = mutableStateOf(false)
        swipeOutStates[compositionKey] = SwipeOutState(
            stateId = state.stateId,
            isDismissed = isDismissed,
        )
        return isDismissed
    }

    fun bindStateIdVariable(parentPath: DivStatePath, divId: String, setter: (String) -> Unit) {
        val key = storageKey(parentPath, divId)
        variableSetters[key] = setter
        activeStates.remove(key)?.let(setter)
    }

    fun unbindStateIdVariable(parentPath: DivStatePath, divId: String) {
        variableSetters.remove(storageKey(parentPath, divId))
    }

    fun clear() {
        activeRootStateId = null
        activeStates.clear()
        swipeOutStates.clear()
        variableSetters.clear()
        renderedStates.clear()
    }

    private class SwipeOutState(
        val stateId: String,
        val isDismissed: MutableState<Boolean>,
    )

    internal class RenderedStates {
        private val states = mutableStateMapOf<Key, Registration>()
        var root: DivData.State? = null
            private set

        fun bindRoot(state: DivData.State): () -> Unit {
            root = state
            return {
                if (root === state) {
                    root = null
                }
            }
        }

        operator fun get(div: DivState, resolver: ExpressionResolver): String? =
            states[Key(div, resolver)]?.state?.stateId

        fun bind(div: DivState, resolver: ExpressionResolver, state: DivState.State): () -> Unit {
            val key = Key(div, resolver)
            val registration = Registration(state)
            states[key] = registration
            return {
                if (states[key] === registration) {
                    states.remove(key)
                }
            }
        }

        fun clear() {
            root = null
            states.clear()
        }

        private class Registration(val state: DivState.State)
        private data class Key(val div: DivState, val resolver: ExpressionResolver)
    }
}

private fun storageKey(parentPath: DivStatePath, divId: String): String =
    "${parentPath.statesString}/$divId"
