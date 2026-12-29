package com.yandex.div.compose.focus

import androidx.compose.ui.focus.FocusRequester
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.actions.ActionTarget
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.actions.filterActionTargets
import com.yandex.div.compose.actions.findActionScope
import com.yandex.div.compose.actions.findClosestActionTargets
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.model.DivBase
import com.yandex.div.runtime.expression.ExpressionResolver
import dev.zacsweers.metro.Inject

@DivViewScope
@Inject
internal class FocusBindingStorage(
    private val reporter: DivReporter,
) {
    /** An element with an `id`, as the actions that address an element find it. */
    open class Target(
        val focusRequester: FocusRequester,
        override val model: DivBase,
        override val resolver: ExpressionResolver,
        override val namespace: String?,
    ) : ActionTarget

    /** An input: the element and the [text] it shows. */
    class InputTarget(
        focusRequester: FocusRequester,
        val text: InputText,
        model: DivBase,
        resolver: ExpressionResolver,
        namespace: String?,
    ) : Target(focusRequester, model, resolver, namespace)

    /** The text an input shows: the formatted text of a masked input. */
    interface InputText {
        /**
         * The length of the shown text, after showing the current value of the variable of the input:
         * the View renderer keeps its field in step with the variable synchronously.
         */
        fun length(): Int

        fun moveCursorToEnd()

        /**
         * Focuses the input, opening its keyboard, and selects the characters between [start] and
         * [end] of the shown text; a reversed range is allowed, an end behind the text is its end.
         */
        fun setCursorPosition(start: Int, end: Int)
    }

    private val targets = mutableMapOf<String, MutableList<Target>>()

    fun register(id: String, target: Target) {
        targets.getOrPut(id) { mutableListOf() }.add(target)
    }

    fun unregister(id: String, target: Target) {
        val registered = targets[id] ?: return
        registered.remove(target)
        if (registered.isEmpty()) targets.remove(id)
    }

    fun findTarget(
        context: DivActionHandlingContext,
        id: String,
        scopeId: String?,
    ): Target? = findActionTarget(targets[id].orEmpty(), context, id, scopeId)

    fun findInput(
        context: DivActionHandlingContext,
        id: String,
        scopeId: String?,
    ): InputTarget? {
        val inputs = targets[id].orEmpty().filterIsInstance<InputTarget>()
        return findActionTarget(inputs, context, id, scopeId)
    }

    private fun <T : Target> findActionTarget(
        candidates: List<T>,
        context: DivActionHandlingContext,
        id: String,
        scopeId: String?,
    ): T? {
        val locator = context.createBlockLocator()
        if (scopeId == null) {
            return single(id, locator.filterActionTargets(candidates))
        }
        val scope = locator.findActionScope(scopeId, context.scopeSearchResolver).getOrElse {
            reporter.reportError(it.message.orEmpty())
            return null
        }
        if (scope != null) {
            val closestTargets = locator.findClosestActionTargets(candidates, scope, context.scopeSearchResolver)
            return single(id, closestTargets, inScope = true)
        }
        val availableTargets = locator.filterActionTargets(candidates)
        return single(id, availableTargets)?.also {
            reporter.reportWarning("Scope with id '$scopeId' not found")
        }
    }

    /**
     * The focus requester of the single element with the [id], or null: a missing or an ambiguous
     * id is not reported here, as `next_focus_ids` resolves it on every focus move.
     */
    fun getFocusRequester(id: String): FocusRequester? = targets[id]?.singleOrNull()?.focusRequester

    private fun <T : Target> single(id: String, found: List<T>, inScope: Boolean = false): T? {
        val suffix = if (inScope) {
            " in scope"
        } else {
            ""
        }
        return when (found.size) {
            1 -> found.single()
            0 -> null.also { reporter.reportError("Element with id '$id' not found$suffix") }
            else -> null.also { reporter.reportError("Element with id '$id' is ambiguous$suffix") }
        }
    }
}
