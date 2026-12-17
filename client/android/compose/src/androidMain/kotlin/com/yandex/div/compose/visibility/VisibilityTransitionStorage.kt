package com.yandex.div.compose.visibility

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivTransitionTrigger
import com.yandex.div.model.DivVisibility
import dev.zacsweers.metro.Inject

@DivViewScope
internal class VisibilityTransitionStorage @Inject constructor() :
    VisibilityTransitionRegistry<DivBase, DivVisibility>(
        visible = DivVisibility.VISIBLE,
        gone = DivVisibility.GONE,
    )

internal fun DivBase.hasVisibilityTransition(): Boolean =
    (transitionIn != null || transitionOut != null) &&
        transitionTriggers?.contains(DivTransitionTrigger.VISIBILITY_CHANGE) != false

@Composable
internal inline fun DivBase.observeRenderedVisibility(
    component: DivLocalComponent = LocalComponent.current,
): DivVisibility {
    val visibility = visibility.observedValue(component = component)
    if (!hasVisibilityTransition()) return visibility

    val state = component.visibilityTransitionStorage.get(this, visibility)
    DisposableEffect(state) {
        state.startObserving(visibility)
        onDispose { state.stopObserving() }
    }
    if (visibility != DivVisibility.GONE) return visibility

    // Content is retained only for an exit animation that is going to run.
    val retainsExit = transitionOut != null && component.animationConfiguration.isEnabledAsState()
    val renderedVisibility = if (retainsExit) state.renderedVisibility(visibility) else visibility
    if (renderedVisibility == DivVisibility.GONE) {
        // The content leaves composition here, so it cannot record its own disappearance.
        SideEffect { state.renderedVisibility = DivVisibility.GONE }
    }
    return renderedVisibility
}
