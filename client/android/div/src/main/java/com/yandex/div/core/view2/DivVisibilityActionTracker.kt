package com.yandex.div.core.view2

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.annotation.AnyThread
import androidx.annotation.MainThread
import androidx.core.os.postDelayed
import androidx.core.view.children
import com.yandex.div.core.dagger.DivScope
import com.yandex.div.core.dagger.ExperimentFlag
import com.yandex.div.core.experiments.Experiment.VISIBILITY_TOKEN_INDEX_ENABLED
import com.yandex.div.core.util.SynchronizedWeakHashMap
import com.yandex.div.core.util.allAppearActions
import com.yandex.div.core.util.allDisappearActions
import com.yandex.div.core.util.binding.BindingTaskType
import com.yandex.div.core.util.doOnHierarchyLayout
import com.yandex.div.core.view2.divs.divBlock
import com.yandex.div.internal.KAssert
import com.yandex.div.internal.KLog
import com.yandex.div.internal.util.duration
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div2.Div
import com.yandex.div2.DivDisappearAction
import com.yandex.div2.DivSightAction
import com.yandex.div2.DivVisibilityAction
import java.util.Collections
import java.util.WeakHashMap
import javax.inject.Inject

@DivScope
internal class DivVisibilityActionTracker @Inject constructor(
    private val viewVisibilityCalculator: ViewVisibilityCalculator,
    @ExperimentFlag(VISIBILITY_TOKEN_INDEX_ENABLED)
    visibilityTokenIndexEnabled: Boolean = VISIBILITY_TOKEN_INDEX_ENABLED.defaultValue,
) {

    private val handler = Handler(Looper.getMainLooper())
    private val appearTrackedTokens = DivVisibilityTokenHolder.create(visibilityTokenIndexEnabled)
    private val disappearTrackedTokens = DivVisibilityTokenHolder.create(visibilityTokenIndexEnabled)

    private val isEnabledObserver = SightActionIsEnabledObserver(
        onEnable = { scope, resolver, view, div, action ->
            when (action) {
                is DivVisibilityAction -> trackVisibilityActions(scope, resolver, view, div, listOf(action), emptyList())
                is DivDisappearAction -> trackVisibilityActions(scope, resolver, view, div, emptyList(), listOf(action))
            }

        },
        onDisable = { scope, resolver, _, _, action ->
            when (action) {
                is DivVisibilityAction -> shouldTrackVisibilityAction(scope, resolver, null, action, 0, appearTrackedTokens)
                is DivDisappearAction -> shouldTrackVisibilityAction(scope, resolver, null, action, 0, disappearTrackedTokens)
            }
        }
    )

    private val visibleActions = WeakHashMap<View, Div>()
    private val enqueuedVisibilityActions = WeakHashMap<View, Any>()
    private val previousVisibilityIsFull = WeakHashMap<View, Boolean>()

    private val divWithWaitingDisappearActions = SynchronizedWeakHashMap<View, Div>()
    // Actions that was more visible than its disappear trigger percent, so they can be triggered for disappearing
    private val appearedForDisappearActions = WeakHashMap<View, MutableSet<DivDisappearAction>>()

    private var hasPostedUpdateVisibilityTask = false

    private fun updateVisibilityTask(divView: Div2View) = Runnable {
        divView.dataComponent.visibilityActionDispatcher.dispatchVisibleViewsChanged(visibleActions)
        hasPostedUpdateVisibilityTask = false
    }

    fun getDivWithWaitingDisappearActions() = divWithWaitingDisappearActions.createMap()

    @AnyThread
    fun updateVisibleViews(viewList: List<View>, divView: Div2View) {
        val visibleIterator = visibleActions.iterator()
        while (visibleIterator.hasNext()) {
            if (visibleIterator.next().key !in viewList) visibleIterator.remove()
        }

        if (!hasPostedUpdateVisibilityTask) {
            hasPostedUpdateVisibilityTask = true
            handler.post(updateVisibilityTask(divView))
        }
    }

    @AnyThread
    fun trackVisibilityActionsOf(
        scope: Div2View,
        resolver: ExpressionResolver,
        view: View?,
        div: Div,
        appearActions: List<DivVisibilityAction> = div.value().allAppearActions,
        disappearActions: List<DivDisappearAction> = div.value().allDisappearActions
    ) {
        if (appearActions.isEmpty() && disappearActions.isEmpty()) return

        // runMainThreadAction checks the current thread and queues off-main calls.
        @Suppress("ThreadConstraint")
        scope.runMainThreadAction(BindingTaskType.DATA) {
            trackVisibilityActionsOnMain(scope, resolver, view, div, appearActions, disappearActions)
        }
    }

    @MainThread
    private fun trackVisibilityActionsOnMain(
        scope: Div2View,
        resolver: ExpressionResolver,
        view: View?,
        div: Div,
        appearActions: List<DivVisibilityAction>,
        disappearActions: List<DivDisappearAction>,
    ) {
        val visibilityActions = appearActions + disappearActions
        val originalDataTag = scope.dataTag
        if (view != null) {
            if (enqueuedVisibilityActions.containsKey(view)) return

            val enqueueToken = Any()
            var wasEnqueued = false
            view.doOnHierarchyLayout(
                action = {
                    val isCurrentEnqueue = !wasEnqueued || enqueuedVisibilityActions[view] === enqueueToken
                    if (scope.dataTag == originalDataTag && isCurrentEnqueue) {
                        isEnabledObserver.observe(view, scope, resolver, div, visibilityActions)
                        trackVisibilityActions(
                            scope,
                            resolver,
                            view,
                            div,
                            appearActions.filterEnabled(resolver),
                            disappearActions.filterEnabled(resolver)
                        )
                    }

                    if (enqueuedVisibilityActions[view] === enqueueToken) {
                        enqueuedVisibilityActions.remove(view)
                    }
                },
                onEnqueuedAction = {
                    wasEnqueued = true
                    enqueuedVisibilityActions[view] = enqueueToken
                }
            )
        } else {
            // Canceling tracking
            isEnabledObserver.cancelObserving(visibilityActions)
            appearActions.forEach { action ->
                shouldTrackVisibilityAction(scope, resolver, null, action, 0, appearTrackedTokens)
            }
            disappearActions.forEach { action ->
                shouldTrackVisibilityAction(scope, resolver, null, action, 0, disappearTrackedTokens)
            }
        }
    }

    fun trackDetachedView(
        view: View,
        div: Div,
        resolver: ExpressionResolver,
        divView: Div2View,
    ) {
        val actions = div.value().disappearActions ?: return
        val enabledActions = actions.filterEnabled(resolver)
        trackVisibilityActions(divView, resolver, view, div, emptyList(), enabledActions)
    }

    /**
     * Dispatches disappear actions for divs that already appeared but haven't dropped below
     * their disappear threshold yet, e.g. when [view] is being permanently removed via cleanup.
     */
    fun dispatchWaitingDisappearActions(scope: Div2View, resolver: ExpressionResolver, view: View) =
        scope.runMainThreadAction(BindingTaskType.LIFECYCLE) {
            dispatchWaitingDisappearActionsOnMain(scope, resolver, view)
        }

    @MainThread
    private fun dispatchWaitingDisappearActionsOnMain(scope: Div2View, resolver: ExpressionResolver, view: View) {
        val actions = appearedForDisappearActions.remove(view)?.toList() ?: return
        divWithWaitingDisappearActions.remove(view)
        if (actions.isEmpty()) return

        actions.forEach { action ->
            val compositeLogId = compositeLogIdOf(scope, action.logId?.evaluate(resolver))
            disappearTrackedTokens.remove(compositeLogId) { emptyToken ->
                handler.removeCallbacksAndMessages(emptyToken)
            }
        }
        scope.dataComponent.visibilityActionDispatcher.dispatchActions(scope, resolver, view, actions.toTypedArray())
    }

    fun startTrackingViewsHierarchy(
        root: View,
        rootDiv: Div?,
        resolver: ExpressionResolver,
        divView: Div2View,
    ) {
        trackViewsHierarchy(root, rootDiv, divView) { currentView, currentDiv ->
            val isViewFullyVisible = viewVisibilityCalculator.isViewFullyVisible(currentView)
            if (isViewFullyVisible && previousVisibilityIsFull[currentView] == true) {
                false
            } else {
                previousVisibilityIsFull[currentView] = isViewFullyVisible
                currentDiv?.let {
                    val childResolver = currentView.divBlock?.expressionResolver ?: resolver
                    trackVisibilityActionsOf(divView, childResolver, currentView, it)
                }
                true
            }
        }
    }

    fun cancelTrackingViewsHierarchy(
        root: View,
        div: Div?,
        resolver: ExpressionResolver,
        divView: Div2View,
    ) {
        trackViewsHierarchy(root, div, divView) { currentView, currentDiv ->
            previousVisibilityIsFull.remove(currentView)
            // Invalidate a pending deferred layout callback for this view.
            enqueuedVisibilityActions.remove(currentView)
            currentDiv?.let {
                val childResolver = currentView.divBlock?.expressionResolver ?: resolver
                trackVisibilityActionsOf(divView, childResolver, null, it)
            }
            true
        }
    }

    private fun trackViewsHierarchy(
        view: View,
        div: Div?,
        divView: Div2View,
        trackAction: (View, Div?) -> Boolean
    ) {
        if (!trackAction(view, div) || view !is ViewGroup) {
            return
        }
        view.children.forEach {
            val childDiv = divView.takeBindingDiv(it)
            trackViewsHierarchy(it, childDiv, divView, trackAction)
        }
    }

    private fun trackVisibilityActions(
        scope: Div2View,
        resolver: ExpressionResolver,
        view: View,
        div: Div,
        appearActions: List<DivVisibilityAction>,
        disappearActions: List<DivDisappearAction>
    ) = scope.runMainThreadAction(BindingTaskType.DATA) {
        val visibilityPercentage = view.let {
            val result = viewVisibilityCalculator.calculateVisibilityPercentage(view)
            updateVisibility(view, div, result, scope)
            result
        }

        appearActions.groupBy { action ->
            action.duration.evaluate(resolver)
        }.forEach { (delayMs, actions) ->
            val actionsToTrack = actions.filterTo(ArrayList(actions.size)) { action ->
                shouldTrackVisibilityAction(scope, resolver, view, action, visibilityPercentage, appearTrackedTokens)
            }
            if (actionsToTrack.isNotEmpty()) {
                startTracking(scope, resolver, view, actionsToTrack, delayMs, appearTrackedTokens)
            }
        }

        disappearActions.groupBy { action ->
            action.duration.evaluate(resolver)
        }.forEach { (delayMs, actions) ->
            val actionsToTrack = actions.filterTo(ArrayList(actions.size)) { action ->
                shouldTrackVisibilityAction(scope, resolver, view, action, visibilityPercentage, disappearTrackedTokens)
            }
            var haveWaitingDisappearActions = false
            actions.forEach {
                val actionVisibilityPercentage = it.visibilityPercentage.evaluate(resolver)
                val needWaiting = visibilityPercentage > actionVisibilityPercentage
                haveWaitingDisappearActions = haveWaitingDisappearActions || needWaiting
                if (needWaiting) {
                    appearedForDisappearActions.getOrPut(view) { mutableSetOf() }.apply { add(it) }
                }
            }
            if (haveWaitingDisappearActions) {
                divWithWaitingDisappearActions[view] = div
            }

            if (actionsToTrack.isNotEmpty()) {
                startTracking(scope, resolver, view, actionsToTrack, delayMs, disappearTrackedTokens)
            }
        }
    }

    /**
     * @return true for action to track, false otherwise.
     */
    private fun shouldTrackVisibilityAction(
        scope: Div2View,
        resolver: ExpressionResolver,
        view: View?,
        action: DivSightAction,
        visibilityPercentage: Int,
        trackedTokens: DivVisibilityTokenHolder
    ): Boolean {
        val trackable = when (action) {
            is DivVisibilityAction -> {
                visibilityPercentage >= action.visibilityPercentage.evaluate(resolver)
            }
            is DivDisappearAction -> {
                (appearedForDisappearActions[view]?.contains(action) ?: false) &&
                    visibilityPercentage <= action.visibilityPercentage.evaluate(resolver)
            }
            else -> {
                KAssert.fail { "Trying to check visibility for class without known visibility range" }
                false
            }
        }

        val compositeLogId = compositeLogIdOf(scope, action.logId?.evaluate(resolver))
        // We are using the original instance of compositeLogId that was placed in 'trackedActionIds' previously
        // so that it can pass reference equality check in handler message queue
        val originalLogId = trackedTokens.getLogId(compositeLogId)

        when {
            view != null && originalLogId == null && trackable -> return true
            view != null && originalLogId == null && !trackable -> Unit
            view != null && originalLogId != null && trackable -> Unit
            view != null && originalLogId != null && !trackable -> cancelTracking(originalLogId, view, action, trackedTokens)
            view == null && originalLogId != null -> cancelTracking(originalLogId, null, action, trackedTokens)
            view == null && originalLogId == null -> Unit
        }
        return false
    }

    private fun startTracking(
        scope: Div2View,
        resolver: ExpressionResolver,
        view: View,
        actions: List<DivSightAction>,
        delayMs: Long,
        trackedTokens: DivVisibilityTokenHolder
    ) {
        val logIds = actions.associateTo(HashMap(actions.size, 1f)) { action ->
            val compositeLogId = compositeLogIdOf(scope, action.logId?.evaluate(resolver))
            KLog.i(TAG) { "startTracking: id=$compositeLogId" }
            return@associateTo compositeLogId to action
        }.let { Collections.synchronizedMap(it) }
        trackedTokens.add(logIds)
        val originalDataLogId = scope.logId
        if (delayMs == 0L) {
            removeWaitingDisappearActions(view, actions)
            val originalDataTag = scope.dataTag
            // Snapshot the actions before visibility tracking can mutate the token.
            val actionsToDispatch = logIds.values.toTypedArray()
            handler.post {
                if (scope.dataTag == originalDataTag && scope.logId == originalDataLogId) {
                    scope.dataComponent.visibilityActionDispatcher
                        .dispatchActions(scope, resolver, view, actionsToDispatch)
                }
            }
            return
        }

        /* We use map of CompositeLogId to DivSightAction as token here, so we can cancel
         * individual actions while still execute the rest of it as a bulk. */
        handler.postDelayed(delayInMillis = delayMs, token = logIds) {
            KLog.i(TAG) { "dispatchActions: id=${logIds.keys.joinToString()}" }
            if (scope.logId == originalDataLogId) {
                val actionsToDispatch = logIds.values
                removeWaitingDisappearActions(view, actionsToDispatch)
                scope.dataComponent.visibilityActionDispatcher
                    .dispatchActions(scope, resolver, view, actionsToDispatch.toTypedArray())
            }
        }
    }

    private fun removeWaitingDisappearActions(view: View, actions: Collection<DivSightAction>) {
        val waitingActions = appearedForDisappearActions[view] ?: return
        actions.filterIsInstance<DivDisappearAction>().forEach(waitingActions::remove)
        if (waitingActions.isEmpty()) {
            appearedForDisappearActions.remove(view)
            divWithWaitingDisappearActions.remove(view)
        }
    }

    private fun cancelTracking(
        compositeLogId: CompositeLogId,
        view: View?,
        action: DivSightAction,
        trackedTokens: DivVisibilityTokenHolder
    ) {
        KLog.i(TAG) { "cancelTracking: id=$compositeLogId" }
        trackedTokens.remove(compositeLogId) { emptyToken ->
            handler.removeCallbacksAndMessages(emptyToken)
        }
        val waitingActions = appearedForDisappearActions[view]
        if (action is DivDisappearAction && view != null && waitingActions != null) {
            waitingActions.remove(action)
            if (waitingActions.isEmpty()) {
                appearedForDisappearActions.remove(view)
                divWithWaitingDisappearActions.remove(view)
            }
        }
    }

    private fun updateVisibility(view: View, div: Div, visibilityPercentage: Int, divView: Div2View) {
        val visible = visibilityPercentage > 0
        if (visible) {
            visibleActions[view] = div
        } else {
            visibleActions.remove(view)
        }

        if (!hasPostedUpdateVisibilityTask) {
            hasPostedUpdateVisibilityTask = true
            handler.post(updateVisibilityTask(divView))
        }
    }

    private fun <T : DivSightAction> List<T>.filterEnabled(resolver: ExpressionResolver) =
        filter { action -> action.isEnabled.evaluate(resolver) }

    private companion object {
        const val TAG = "DivVisibilityActionTracker"
    }
}
