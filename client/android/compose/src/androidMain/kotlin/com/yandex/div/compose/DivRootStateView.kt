package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LookaheadScope
import com.yandex.div.compose.context.DivViewContext
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.state.WithRootStatePath
import com.yandex.div.compose.tooltips.TooltipsHost
import com.yandex.div.compose.views.DivBlockView
import com.yandex.div.compose.views.DivVisibilityState
import com.yandex.div.compose.views.observeDivVisibility
import com.yandex.div.compose.views.state.StateChangeSceneState
import com.yandex.div.compose.views.state.TransitioningStateContent
import com.yandex.div.model.DivData
import com.yandex.div.model.DivTransitionSelector
import com.yandex.div.model.DivTransitionTrigger

/**
 * The root state of a card.
 *
 * When the outgoing or the incoming data allows transitions on data change, replacing the data or
 * switching the root state runs in a scene of its own, the same way a div-state switches its states.
 */
@Composable
internal fun DivRootStateView(
    viewContext: DivViewContext,
    state: DivData.State,
    modifier: Modifier,
) {
    // The outgoing card stays composed until the scene has captured it, so every state brings
    // the context of its own data.
    val sceneState = remember(viewContext, state) {
        StateChangeSceneState(key = viewContext to state.stateId, div = state.div) {
            CompositionLocalProvider(
                LocalDivViewContext provides viewContext,
                LocalComponent provides viewContext.rootLocalComponent,
            ) {
                RootStateContent(state, Modifier)
            }
        }
    }
    val sceneUsage = remember { RootSceneUsage() }
    val allowsTransitions = viewContext.component.data.transitionAnimationSelector
        .observedValue()
        .allowsDataChange()
    val useScene = LocalComponent.current.animationConfiguration.isEnabledAsState() &&
        sceneUsage.isNeeded(sceneState, allowsTransitions)
    if (useScene) {
        RootStateScene(
            modifier = modifier,
            initialState = sceneUsage.shownState ?: sceneState,
            activeState = sceneState,
        )
    } else {
        RootStateContent(state, modifier)
    }
    // One host for the card, whichever way its root state is shown.
    WithRootStatePath(state.stateId) {
        TooltipsHost()
    }
    SideEffect {
        sceneUsage.update(sceneState, allowsTransitions, useScene)
    }
}

@Composable
private fun RootStateScene(
    modifier: Modifier,
    initialState: StateChangeSceneState,
    activeState: StateChangeSceneState,
) {
    val boundaryVisibility = remember { DivVisibilityState() }
    // Bounds need a lookahead pass, and adding it later restarts the scene. The next data is not
    // known in advance, so the pass is always there.
    LookaheadScope {
        TransitioningStateContent(
            modifier = modifier.observeDivVisibility(boundaryVisibility),
            transitionModifier = Modifier,
            lookaheadScope = this,
            initialState = remember { initialState },
            activeState = activeState,
            trigger = DivTransitionTrigger.DATA_CHANGE,
            boundaryVisibility = boundaryVisibility,
            onTransitionFinished = {},
            // The root gets the constraints of the view, as it does without the scene.
            propagateMinConstraints = true,
        )
    }
}

@Composable
private fun RootStateContent(state: DivData.State, modifier: Modifier) {
    val renderedStates = LocalComponent.current.stateStorage.renderedStates
    DisposableEffect(renderedStates, state) {
        val unbind = renderedStates.bindRoot(state)
        onDispose(unbind)
    }
    WithRootStatePath(state.stateId) {
        key(state.stateId) {
            DivBlockView(data = state.div, modifier = modifier)
        }
    }
}

/**
 * Div2View animates a replacement that the outgoing or the incoming data allows. The scene also stays
 * for as long as a root state it has brought in is shown, so the card is not composed anew.
 */
private class RootSceneUsage {
    var shownState: StateChangeSceneState? = null
        private set
    private var shownAllowsTransitions = false
    private var sceneStateKey: Any? = null

    fun isNeeded(state: StateChangeSceneState, allowsTransitions: Boolean): Boolean {
        return allowsTransitions ||
            state.key == sceneStateKey ||
            state.key != shownState?.key && shownAllowsTransitions
    }

    fun update(state: StateChangeSceneState, allowsTransitions: Boolean, sceneUsed: Boolean) {
        shownState = state
        shownAllowsTransitions = allowsTransitions
        sceneStateKey = state.key.takeIf { sceneUsed }
    }
}

private fun DivTransitionSelector.allowsDataChange(): Boolean =
    this == DivTransitionSelector.DATA_CHANGE || this == DivTransitionSelector.ANY_CHANGE
