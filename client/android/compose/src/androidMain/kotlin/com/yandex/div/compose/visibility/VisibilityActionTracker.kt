package com.yandex.div.compose.visibility

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.yandex.div.compose.actions.DivActionHandler
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.di.Names
import com.yandex.div.model.DivDisappearAction
import com.yandex.div.model.DivSightAction
import com.yandex.div.model.DivVisibilityAction
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.expression.evaluate
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@DivViewScope
@Inject
internal class VisibilityActionTracker(
    private val actionHandler: DivActionHandler,
    @param:Named(Names.MAIN_COROUTINE_SCOPE)
    private val mainCoroutineScope: CoroutineScope
) {
    private val pendingActions = mutableMapOf<TrackedAction, Job>()
    private val eligibleDisappearActions = mutableSetOf<TrackedAction>()

    fun isLimitReached(
        context: DivActionHandlingContext,
        action: DivSightAction,
        limit: Int
    ): Boolean = limit > 0 && (context.sightActionCounts[action] ?: 0) >= limit

    fun onVisibilityChanged(
        context: DivActionHandlingContext,
        action: DivVisibilityAction,
        isVisible: Boolean
    ) {
        val trackedAction = TrackedAction(context, action)
        if (!isVisible) {
            cancelAction(trackedAction)
        } else {
            scheduleAction(trackedAction)
        }
    }

    fun onVisibilityChanged(
        context: DivActionHandlingContext,
        action: DivDisappearAction,
        isVisible: Boolean
    ) {
        val trackedAction = TrackedAction(context, action)
        when {
            isVisible -> {
                eligibleDisappearActions.add(trackedAction)
                cancelAction(trackedAction)
            }
            // The element of a disabled action is not tracked anymore, it has not disappeared.
            !trackedAction.isEnabled() -> {
                eligibleDisappearActions.remove(trackedAction)
                cancelAction(trackedAction)
            }
            else -> scheduleAction(trackedAction)
        }
    }

    fun onContentUnbound() {
        val actions = eligibleDisappearActions.toList()
        eligibleDisappearActions.clear()
        actions.forEach(::cancelAction)
        actions.forEach(::triggerIfNeeded)
    }

    private fun triggerIfNeeded(trackedAction: TrackedAction) {
        val (context, action) = trackedAction
        // The action handler skips a disabled action, so it must not spend the limit.
        if (!trackedAction.isEnabled()) return
        val limit = action.logLimit.evaluate(context.expressionResolver).toInt()
        if (limit == 0) {
            actionHandler.handle(context, action)
            return
        }
        val count = context.sightActionCounts[action] ?: 0
        if (count < limit) {
            context.sightActionCounts[action] = count + 1
            actionHandler.handle(context, action)
        }
    }

    private fun scheduleAction(trackedAction: TrackedAction) {
        cancelAction(trackedAction)
        val (context, action) = trackedAction
        val duration = action.duration.evaluate(context.expressionResolver)
        if (duration == 0L) {
            eligibleDisappearActions.remove(trackedAction)
            // The scope may use Main.immediate and run the action inline during layout.
            // Queue it on Main to avoid updating the adapter before layout completes.
            mainCoroutineScope.launch(Dispatchers.Main) {
                triggerIfNeeded(trackedAction)
            }
        } else {
            pendingActions[trackedAction] = mainCoroutineScope.launch {
                delay(duration)
                pendingActions.remove(trackedAction)
                eligibleDisappearActions.remove(trackedAction)
                triggerIfNeeded(trackedAction)
            }
        }
    }

    private fun cancelAction(trackedAction: TrackedAction) {
        pendingActions.remove(trackedAction)?.cancel()
    }
}

/**
 * A sight action together with the scope of the element that declares it.
 */
private data class TrackedAction(
    val context: DivActionHandlingContext,
    val action: DivSightAction,
) {
    fun isEnabled(): Boolean = action.isEnabled.evaluate(context.expressionResolver)
}

@Composable
@Suppress("ComposableNaming")
internal fun VisibilityActionTracker.onComposition() {
    val host = LocalVisibilityHost.current ?: return
    DisposableEffect(this, host) {
        val contentUnboundCallback = { onContentUnbound() }
        host.addContentUnboundCallback(contentUnboundCallback)
        onDispose {
            host.removeContentUnboundCallback(contentUnboundCallback)
        }
    }
}

private val DivSightAction.duration: Expression<Long>
    get() {
        return when (this) {
            is DivVisibilityAction -> visibilityDuration
            is DivDisappearAction -> disappearDuration
            else -> Expression.constant(0L)
        }
    }
