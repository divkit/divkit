package com.yandex.div.compose.actions

import com.yandex.div.model.DivBase
import com.yandex.div.runtime.action.DivBlock
import com.yandex.div.runtime.action.DivBlockLocator
import com.yandex.div.runtime.expression.ExpressionResolver

/** Identifies a live binding. The renderer compares the model and resolver by instance. */
internal interface ActionTarget {
    val model: DivBase
    val resolver: ExpressionResolver
    /**
     * The state-path namespace of the tree that contains the element. The card uses `null`.
     * A tooltip's content and substrate each have a separate namespace.
     */
    val namespace: String?
}

internal fun <T : ActionTarget> DivBlockLocator.filterActionTargets(
    candidates: Collection<T>,
    scope: DivBlock? = null,
): List<T> {
    val available = candidates.filter { target ->
        anyActionBlock { block -> (scope == null || block.isInActionSubtreeOf(scope)) && block.matches(target) }
    }
    if (scope == null) {
        return available
    }
    // A card or popup takes precedence over descendant popups opened from that tree.
    return available.filter { it.namespace == scope.path.namespace }.ifEmpty { available }
}

internal fun <T : ActionTarget> DivBlockLocator.findClosestActionTargets(
    candidates: Collection<T>,
    scope: DivBlock,
    resolver: ExpressionResolver,
): List<T> {
    val availableTargets = filterActionTargets(candidates, scope)
    if (availableTargets.size <= 1) {
        return availableTargets
    }

    val closestBlock = findInActionSnapshot(
        divId = null,
        actionResolver = resolver,
        matches = { block ->
            block.isInActionSubtreeOf(scope) && availableTargets.any { block.matches(it) }
        },
    ).getOrNull() ?: return availableTargets
    return availableTargets.filter { closestBlock.matches(it) }
}

internal fun DivBlockLocator.findActionScope(
    scopeId: String,
    resolver: ExpressionResolver,
): Result<DivBlock?> {
    val cardScope = findInActionSnapshot(scopeId, resolver) { it.path.namespace == null }
    val scope = if (cardScope.exceptionOrNull() is DivBlockLocator.MissingTarget) {
        findInActionSnapshot(scopeId, resolver) { it.path.namespace != null }
    } else {
        cardScope
    }
    return scope.recoverCatching {
        if (it is DivBlockLocator.MissingTarget) {
            null
        } else {
            throw IllegalArgumentException("Scope with id '$scopeId' is ambiguous", it)
        }
    }
}

private fun DivBlock.matches(target: ActionTarget): Boolean =
    path.namespace == target.namespace &&
        div.value() === target.model &&
        expressionResolver === target.resolver

