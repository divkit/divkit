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
    private val permanentStateStorage: PermanentStateStorage,
    private val rootStates: MutableState<List<DivData.State>>,
    private val viewContextStorage: DivViewContextStorage,
) : RootStateProvider {
    private var activeRootStateId by mutableStateOf(permanentStateStorage.getRootState(data))
    private val activeStates = mutableStateMapOf<String, String>()
    private val permanentStates = mutableStateMapOf<String, String>().apply {
        putAll(permanentStateStorage.getStates(data))
    }
    private val swipeOutStates = mutableMapOf<Long, SwipeOutState>()
    private val variableSetters = mutableMapOf<String, (String) -> Unit>()
    val renderedStates = RenderedStates()

    override fun getActiveRootState(states: List<DivData.State>): DivData.State? {
        return states.find { it.stateId == activeRootStateId } ?: states.firstOrNull()
    }

    fun getActiveState(parentPath: DivStatePath, divId: String): String? {
        return activeStates[storageKey(parentPath, divId)]
    }

    /**
     * The state that was selected permanently when the view context was created. A state bound to
     * a variable has it only until the variable takes it over, see [bindStateIdVariable].
     */
    fun getPermanentState(parentPath: DivStatePath, divId: String): String? {
        return permanentStates[storageKey(parentPath, divId)]
    }

    /**
     * Switches the root state and the last state of [divStatePath]. The pairs before the last one
     * only address its parent and are not switched, even when they name an inactive state.
     */
    fun setActiveState(divStatePath: DivStatePath, temporary: Boolean = true) {
        val viewContext = viewContextStorage.get(data)
        val states = rootStates.value
        val rootDiv = states.find { it.stateId == divStatePath.topLevelStateId }?.div
        val target = rootDiv?.let {
            viewContext?.findStateTargets(divStatePath, it, viewContext.rootLocalComponent)?.firstOrNull()
        }
        setActiveState(divStatePath, target, temporary)
        // The root state becomes permanent only when the action switches it.
        if (!temporary && getActiveRootState(states)?.stateId != divStatePath.topLevelStateId) {
            permanentStateStorage.setRootState(data, divStatePath.topLevelStateId)
        }
        activeRootStateId = divStatePath.topLevelStateId
    }

    /**
     * Switches the last state of [divStatePath], which is the element [target] when it is known.
     * A path with a namespace addresses a state outside the card, in the content of a tooltip.
     */
    fun setActiveState(divStatePath: DivStatePath, target: DivStateTarget?, temporary: Boolean = true) {
        val states = divStatePath.getStates()
        val (divId, stateId) = states.lastOrNull() ?: return
        var parentPath = DivStatePath.fromState(divStatePath.topLevelStateId)
        divStatePath.namespace?.let { parentPath = parentPath.withNamespace(it) }
        states.dropLast(1).forEach { (parentDivId, parentStateId) ->
            parentPath = parentPath.append(parentDivId, parentStateId, parentStateId)
        }
        applyState(parentPath, divId, stateId, target, temporary)
    }

    private fun applyState(
        parentPath: DivStatePath,
        divId: String,
        stateId: String,
        target: DivStateTarget?,
        temporary: Boolean,
    ) {
        val key = storageKey(parentPath, divId)
        val setter = variableSetters[key]
        val variableName = target?.state?.stateIdVariable
        val isApplied = if (setter != null) {
            activeStates.remove(key)
            setter(stateId)
            true
        } else if (variableName != null) {
            activeStates.remove(key)
            // The variable is not bound yet: the permanent state must not be restored over it.
            permanentStates.remove(key)
            setStateVariable(target.component, variableName, stateId)
        } else {
            activeStates[key] = stateId
            true
        }
        // A state the element does not declare must not replace its permanent selection.
        if (!temporary && isApplied && target.declares(stateId)) {
            permanentStateStorage.setState(data, key, stateId)
        }
    }

    private fun setStateVariable(component: DivLocalComponent, name: String, stateId: String): Boolean {
        val variable = component.expressionResolver.variableSource.getMutableVariable(name)
        if (variable == null) {
            component.reporter.reportError("Unknown variable: $name")
            return false
        }
        if (!variable.isStringVariable) {
            component.reporter.reportError("variable [$name] is not a string variable")
            return false
        }
        return try {
            variable.setValueDirectly(stateId)
            true
        } catch (e: VariableMutationException) {
            component.reporter.reportError(e)
            false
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

    /**
     * Makes the variable behind [setter] hold the selection of the element. A selection stored
     * before that is handed over to the variable: the pending one, otherwise [permanentStateId],
     * which is the permanent state of the element when it can be restored over the variable. The
     * permanent state is handed over once per view context, later the variable is not overridden.
     */
    fun bindStateIdVariable(
        parentPath: DivStatePath,
        divId: String,
        permanentStateId: String? = null,
        setter: (String) -> Unit,
    ) {
        val key = storageKey(parentPath, divId)
        variableSetters[key] = setter
        val restoredStateId = permanentStateId.takeIf { permanentStates.remove(key) != null }
        (activeStates.remove(key) ?: restoredStateId)?.let(setter)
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

/** An element that is not found cannot be checked: its selection is kept until it appears. */
private fun DivStateTarget?.declares(stateId: String): Boolean =
    this == null || state.states.any { it.stateId == stateId }
