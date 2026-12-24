package com.yandex.div.compose.views.state

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.state.LocalDivStatePath
import com.yandex.div.compose.state.findState
import com.yandex.div.compose.state.pathId
import com.yandex.div.compose.utils.applyIf
import com.yandex.div.compose.utils.isWrapContent
import com.yandex.div.compose.utils.reportError
import com.yandex.div.compose.utils.toAlignment
import com.yandex.div.compose.variables.mutableStateFromStringVariable
import com.yandex.div.compose.views.DivBlockView
import com.yandex.div.compose.views.DivContentDecorator
import com.yandex.div.compose.views.DivVisibilityState
import com.yandex.div.compose.views.modifiers.clipToBounds
import com.yandex.div.compose.views.modifiers.padding
import com.yandex.div.compose.views.observeDivVisibility
import com.yandex.div.compose.views.transition.LocalStateChangeTransitionContext
import com.yandex.div.compose.views.transition.WithChangeBoundsScope
import com.yandex.div.compose.views.transition.containsStateChangeTransitions
import com.yandex.div.compose.views.transition.hasChangeBounds
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.DivAlignmentHorizontal
import com.yandex.div.model.DivAlignmentVertical
import com.yandex.div.model.DivState
import com.yandex.div.model.DivTransitionSelector
import com.yandex.div.model.DivTransitionTrigger
import com.yandex.div.runtime.expression.evaluate

@Composable
internal fun DivStateView(
    modifier: Modifier,
    data: DivState,
    decorator: DivContentDecorator,
) {
    val boundaryVisibility = remember { DivVisibilityState() }
    ResolveDivState(data) { parentPath, divId, activeState ->
        val component = LocalComponent.current
        val swipeOutState = component.stateStorage.getSwipeOutState(
            compositionKey = component.compositionKeyStorage.get(data),
            state = activeState,
        )
        if (swipeOutState?.value == true) {
            return@ResolveDivState
        }

        val transitionContentState = remember { StateChangeContentState(activeState) }

        SwipeOutBox(
            state = activeState,
            modifier = modifier,
            onSwipeOut = { swipeOutState?.value = true },
        ) { parentModifier ->
            decorator.Content(parentModifier) { contentModifier ->
                StateContent(
                    contentModifier,
                    data,
                    parentPath,
                    divId,
                    activeState,
                    transitionContentState,
                    boundaryVisibility,
                )
            }
        }
    }
}

@Composable
private fun StateContent(
    modifier: Modifier,
    data: DivState,
    parentPath: DivStatePath,
    divId: String,
    activeState: DivState.State,
    transitionContentState: StateChangeContentState,
    boundaryVisibility: DivVisibilityState,
) {
    val component = LocalComponent.current
    val contentModifier = modifier
        .applyIf(data.clipToBounds.observedValue()) {
            clipToBounds(
                data = data,
                hasWildcardExtensions = component.wildcardExtensions.isNotEmpty(),
            )
        }
        .observeDivVisibility(boundaryVisibility)
        .padding(data.paddings)
    val selector = data.transitionAnimationSelector.observedValue()
    val transitionsEnabled = selector == DivTransitionSelector.STATE_CHANGE ||
        selector == DivTransitionSelector.ANY_CHANGE
    val animationsEnabled = component.animationConfiguration.isEnabledAsState()
    val committedState = transitionContentState.committedState
    val transitionsAvailable = transitionsEnabled && animationsEnabled
    val hasChangeBounds = data.hasChangeBounds(transitionsAvailable)
    val (activeStateHasTransitions, committedStateHasTransitions) = rememberTransitionPresence(
        transitionsAvailable,
        activeState = activeState,
        committedState = committedState,
    )
    val useTransitionContent = transitionContentState.shouldUseTransitionContent(
        activeState = activeState,
        transitionsAvailable = transitionsAvailable,
        activeStateHasTransitions = hasChangeBounds || activeStateHasTransitions,
        committedStateHasTransitions = committedStateHasTransitions,
    )

    if (useTransitionContent) {
        val transitionModifier = Modifier
            .applyIf(!data.width.isWrapContent) { fillMaxWidth() }
            .applyIf(!data.height.isWrapContent) { fillMaxHeight() }
        WithChangeBoundsScope(hasChangeBounds) { lookaheadScope ->
            TransitioningStateContent(
                modifier = contentModifier,
                transitionModifier = transitionModifier,
                lookaheadScope = lookaheadScope,
                initialState = rememberSceneState(parentPath, divId, committedState),
                activeState = rememberSceneState(parentPath, divId, activeState),
                trigger = DivTransitionTrigger.STATE_CHANGE,
                boundaryVisibility = boundaryVisibility,
                onTransitionFinished = transitionContentState::onTransitionFinished,
            )
        }
    } else {
        RegularStateContent(contentModifier, activeState.observedContentAlignment(), parentPath, divId, activeState)
    }
    SideEffect {
        transitionContentState.updateAfterComposition(activeState, useTransitionContent)
    }
}

@Composable
private fun rememberSceneState(
    parentPath: DivStatePath,
    divId: String,
    state: DivState.State,
): StateChangeSceneState {
    return remember(parentPath, divId, state) {
        StateChangeSceneState(
            key = state.stateId,
            div = state.div,
            contentAlignment = { state.observedContentAlignment() },
        ) {
            WithStatePath(parentPath, divId, state) {
                state.div?.let { DivBlockView(it) }
            }
        }
    }
}

@Composable
private fun DivState.State.observedContentAlignment(): Alignment {
    val stateData = div?.value()
    return toAlignment(
        stateData?.alignmentHorizontal.observedValue(DivAlignmentHorizontal.START),
        stateData?.alignmentVertical.observedValue(DivAlignmentVertical.TOP),
    )
}

@Composable
private fun RegularStateContent(
    modifier: Modifier,
    contentAlignment: Alignment,
    parentPath: DivStatePath,
    divId: String,
    activeState: DivState.State,
) {
    val transitionContext = LocalStateChangeTransitionContext.current
    Box(
        modifier = modifier,
        contentAlignment = contentAlignment,
    ) {
        WithStatePath(parentPath, divId, activeState) {
            CompositionLocalProvider(
                LocalStateChangeTransitionContext provides transitionContext.copy(scope = null)
            ) {
                activeState.div?.let { DivBlockView(it) }
            }
        }
    }
}

@Composable
private fun rememberTransitionPresence(
    transitionsAvailable: Boolean,
    activeState: DivState.State,
    committedState: DivState.State,
): Pair<Boolean, Boolean> = remember(transitionsAvailable, activeState.div, committedState.div) {
    if (!transitionsAvailable) {
        false to false
    } else {
        val activeHasTransitions = activeState.div.containsStateChangeTransitions()
        val committedHasTransitions = if (activeState.div === committedState.div) {
            activeHasTransitions
        } else {
            committedState.div.containsStateChangeTransitions()
        }
        activeHasTransitions to committedHasTransitions
    }
}

@Composable
internal fun WithDivState(
    divState: DivState,
    content: @Composable (DivState.State) -> Unit,
) {
    ResolveDivState(divState) { parentPath, divId, activeState ->
        WithStatePath(parentPath, divId, activeState) {
            content(activeState)
        }
    }
}

@Composable
private fun ResolveDivState(
    divState: DivState,
    content: @Composable (DivStatePath, String, DivState.State) -> Unit,
) {
    val parentPath = LocalDivStatePath.current
    val divId = divState.pathId
    if (divId == null) {
        reportError("DivState id is missing at path '$parentPath'")
    }

    val activeState = divState.rememberActiveState(parentPath) ?: return
    val component = LocalComponent.current
    val stateStorage = component.stateStorage
    val resolver = component.expressionResolver
    if (divId != null) {
        // Parent triggers can look up the selected state before this node's effects run.
        val unbind = remember(stateStorage, divState, resolver, activeState) {
            stateStorage.renderedStates.bind(divState, resolver, activeState)
        }
        DisposableEffect(unbind) {
            onDispose(unbind)
        }
    }
    content(parentPath, divId.orEmpty(), activeState)
}

@Composable
private fun WithStatePath(
    parentPath: DivStatePath,
    divId: String,
    state: DivState.State,
    content: @Composable () -> Unit,
) {
    val childPath = parentPath.append(
        divId,
        state.stateId,
        state.stateId
    )
    CompositionLocalProvider(LocalDivStatePath provides childPath) {
        content()
    }
}

@Composable
private fun DivState.rememberActiveState(
    parentPath: DivStatePath
): DivState.State? {
    val component = LocalComponent.current
    val stateStorage = component.stateStorage
    val divId = pathId
    val variableState = stateIdVariable?.let { mutableStateFromStringVariable(it) }
    val storedStateId = divId?.let { stateStorage.getActiveState(parentPath, it) }
    val expressionResolver = component.expressionResolver

    if (divId != null && variableState != null) {
        DisposableEffect(parentPath, divId, variableState) {
            stateStorage.bindStateIdVariable(parentPath, divId) { variableState.value = it }
            onDispose { stateStorage.unbindStateIdVariable(parentPath, divId) }
        }
    }

    val activeStateId = storedStateId
        ?: variableState?.value
        ?: remember(defaultStateId, expressionResolver) {
            defaultStateId?.evaluate(expressionResolver)
        }
    return resolveState(activeStateId)
}

@Composable
private fun DivState.resolveState(activeStateId: String?): DivState.State? {
    val matched = activeStateId?.let { id -> states.find { it.stateId == id } }
    if (matched == null && activeStateId != null) {
        reportError("State with id '$activeStateId' not found")
    }
    return findState(activeStateId) ?: run {
        reportError("DivState has no states")
        null
    }
}
