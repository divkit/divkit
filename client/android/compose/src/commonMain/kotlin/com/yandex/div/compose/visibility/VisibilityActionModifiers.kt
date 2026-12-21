package com.yandex.div.compose.visibility

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedIntValue
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivDisappearAction
import com.yandex.div.model.DivSightAction
import com.yandex.div.model.DivVisibilityAction

@Composable
internal fun Modifier.visibilityActions(data: DivBase): Modifier {
    val visibilityActions = data.visibilityActions
        ?: data.visibilityAction?.let { listOf(it) }
        ?: emptyList()
    return this
        .visibilityActions(visibilityActions)
        .disappearActions(data.disappearActions.orEmpty())
}

@Composable
private fun Modifier.visibilityActions(actions: List<DivVisibilityAction>): Modifier {
    if (actions.isEmpty()) {
        return this
    }

    val component = LocalComponent.current
    val actionHandlingContext = component.actionHandlingContext
    val visibilityActionTracker = component.visibilityActionTracker
    var modifier = this
    actions.forEach { action ->
        modifier = modifier.onDivVisibilityChanged(
            minFractionVisible = action.visibilityPercentage.observedValue() / 100f,
            isEnabled = visibilityActionTracker.isTracked(context = actionHandlingContext, action = action),
        ) {
            visibilityActionTracker.onVisibilityChanged(
                context = actionHandlingContext,
                action = action,
                isVisible = it
            )
        }
    }
    return modifier
}

@Composable
private fun Modifier.disappearActions(actions: List<DivDisappearAction>): Modifier {
    if (actions.isEmpty()) {
        return this
    }

    val component = LocalComponent.current
    val actionHandlingContext = component.actionHandlingContext
    val visibilityActionTracker = component.visibilityActionTracker
    var modifier = this
    actions.forEach { action ->
        modifier = modifier.onDivVisibilityChanged(
            minFractionVisible = action.visibilityPercentage.observedValue() / 100f,
            isEnabled = visibilityActionTracker.isTracked(context = actionHandlingContext, action = action),
        ) {
            visibilityActionTracker.onVisibilityChanged(
                context = actionHandlingContext,
                action = action,
                isVisible = it
            )
        }
    }
    return modifier
}

/**
 * An action that is disabled or has reached its limit is not tracked, and a disabled one starts over
 * when it becomes enabled. Its modifier stays in the chain, so that the modifiers of the other actions
 * keep their nodes.
 */
@Composable
private fun VisibilityActionTracker.isTracked(
    context: DivActionHandlingContext,
    action: DivSightAction
): Boolean {
    return action.isEnabled.observedValue() && !isLimitReached(
        context = context,
        action = action,
        limit = action.logLimit.observedIntValue()
    )
}
