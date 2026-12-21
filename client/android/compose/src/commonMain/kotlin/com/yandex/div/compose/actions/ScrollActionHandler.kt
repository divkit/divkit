package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.scroll.ScrollTarget
import com.yandex.div.compose.scroll.ScrollTargetStorage
import com.yandex.div.model.DivActionScrollBy
import com.yandex.div.model.DivActionScrollDestination
import com.yandex.div.model.DivActionScrollTo
import com.yandex.div.render.common.animation.DivAnimationsEnabledProvider
import com.yandex.div.runtime.expression.evaluate
import dev.zacsweers.metro.Inject

@DivViewScope
@Inject
internal class ScrollActionHandler(
    private val animationsEnabledProvider: DivAnimationsEnabledProvider,
    private val reporter: DivReporter,
    private val targetStorage: ScrollTargetStorage,
) {
    fun handle(context: DivActionHandlingContext, action: DivActionScrollTo, scopeId: String? = null) {
        val resolver = context.expressionResolver
        val id = action.id.evaluate(resolver)
        val duration = action.duration?.evaluate(resolver)?.toInt()
        val animated = action.animated.evaluate(resolver) &&
            animationsEnabledProvider.isAnimationsEnabled() && duration != 0
        when (val destination = action.destination) {
            is DivActionScrollDestination.Index -> {
                val index = destination.value.value.evaluate(resolver)
                withTarget(context, id, scopeId) { target ->
                    if (index in 0L until target.items.size.toLong()) {
                        target.scrollTo(index.toInt(), animated, false, duration)
                    } else {
                        reporter.reportError("Scroll index $index is not in range [0, ${target.items.size}) for '$id'")
                    }
                }
            }
            is DivActionScrollDestination.ItemId -> {
                val itemId = destination.value.value.evaluate(resolver)
                withTarget(context, id, scopeId) { target ->
                    val indices = target.items.indices.filter { target.items[it].value().id == itemId }
                    when (indices.size) {
                        0 -> reporter.reportError("No item with id '$itemId' found in '$id' for scroll_to action")
                        1 -> target.scrollTo(indices.single(), animated, false, duration)
                        else -> reporter.reportError(
                            "Several items with id '$itemId' found in '$id' for scroll_to action"
                        )
                    }
                }
            }
            is DivActionScrollDestination.Start -> withTarget(context, id, scopeId) { target ->
                if (target.items.isNotEmpty()) target.scrollTo(0, animated, false, duration)
            }
            is DivActionScrollDestination.End -> withTarget(context, id, scopeId) { target ->
                if (target.items.isNotEmpty()) target.scrollTo(target.items.lastIndex, animated, true, duration)
            }
            is DivActionScrollDestination.Offset -> {
                val offset = destination.value.value.evaluate(resolver).toInt()
                withTarget(context, id, scopeId) { target -> target.scrollToOffset(offset, animated, duration) }
            }
        }
    }

    fun handle(context: DivActionHandlingContext, action: DivActionScrollBy, scopeId: String? = null) {
        val resolver = context.expressionResolver
        val id = action.id.evaluate(resolver)
        val step = action.itemCount.evaluate(resolver).toInt()
        val offset = action.offset.evaluate(resolver).toInt()
        val overflow = action.overflow.evaluate(resolver)
        val duration = action.duration?.evaluate(resolver)?.toInt()
        val animated = action.animated.evaluate(resolver) &&
            animationsEnabledProvider.isAnimationsEnabled() && duration != 0
        withTarget(context, id, scopeId, DivActionScrollBy.TYPE) { target ->
            if (step != 0 || offset != 0) target.scrollBy(step, offset, overflow, animated, duration)
        }
    }

    private fun withTarget(
        context: DivActionHandlingContext,
        id: String,
        scopeId: String?,
        actionType: String = DivActionScrollTo.TYPE,
        action: (ScrollTarget) -> Unit,
    ) {
        val locator = context.createBlockLocator()
        val targets = targetStorage.get(id)
        if (scopeId == null) {
            val availableTargets = locator.filterActionTargets(targets)
            when (availableTargets.size) {
                0 -> reporter.reportError("No scrollable element with id '$id' found for $actionType action")
                1 -> action(availableTargets.single())
                else -> reporter.reportError("Several scrollable elements with id '$id' found for $actionType action")
            }
            return
        }

        val scope = locator.findActionScope(scopeId, context.scopeSearchResolver).getOrElse {
            reporter.reportError(it.message.orEmpty())
            return
        }
        val candidates = locator.filterActionTargets(targets, scope)
        val suffix = if (scope == null) "" else " in scope"
        when (candidates.size) {
            0 -> reporter.reportError("Element with id '$id' not found$suffix")
            1 -> {
                if (scope == null) {
                    reporter.reportWarning("Scope with id '$scopeId' not found")
                }
                action(candidates.single())
            }
            else -> {
                val message = if (scope == null) {
                    "Scope with id '$scopeId' not found"
                } else {
                    "Element with id '$id' is ambiguous in scope"
                }
                reporter.reportError(message)
            }
        }
    }
}
