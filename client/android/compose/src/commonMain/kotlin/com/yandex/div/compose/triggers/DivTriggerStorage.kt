package com.yandex.div.compose.triggers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.yandex.div.compose.actions.DivActionHandler
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.di.DivLocalScope
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivTrigger
import com.yandex.div.model.DivTrigger.Mode
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.expression.observeWithInitialValue
import dev.zacsweers.metro.Inject

/**
 * The triggers of a scope. They are observed while at least one observer is attached: an element
 * observes its own scope while it is composed, and the collection owner that built it observes the
 * same scope while the owner is composed.
 */
@DivLocalScope
@Inject
internal class DivTriggerStorage(
    private val actionHandler: DivActionHandler,
    private val actionHandlingContext: DivActionHandlingContext,
    private val expressionResolver: ExpressionResolver
) {

    private class Item(
        private val trigger: DivTrigger,
        private val expressionResolver: ExpressionResolver,
        private val handleActions: (actions: List<DivAction>) -> Unit
    ) {
        private var mode = trigger.mode.evaluate(expressionResolver)
        private var lastCondition: Boolean = false
        private var conditionSubscription: AutoCloseable? = null

        private fun onConditionChanged(condition: Boolean) {
            val wasSatisfied = lastCondition
            lastCondition = condition
            if (!condition) return
            mode = trigger.mode.evaluate(expressionResolver)
            when (mode) {
                Mode.ON_CONDITION -> if (!wasSatisfied) handleActions(trigger.actions)
                Mode.ON_VARIABLE -> handleActions(trigger.actions)
            }
        }

        fun startObserving() {
            conditionSubscription = trigger.condition
                .observeWithInitialValue(expressionResolver, this::onConditionChanged)
        }

        fun stopObserving() {
            conditionSubscription?.close()
            conditionSubscription = null
        }
    }

    private val items = mutableListOf<Item>()
    private var observerCount = 0

    fun add(trigger: DivTrigger) {
        val item = Item(trigger, expressionResolver, this::handle)
        items.add(item)

        if (observerCount > 0) {
            item.startObserving()
        }
    }

    fun startObserving() {
        if (observerCount++ == 0) {
            items.forEach { it.startObserving() }
        }
    }

    fun stopObserving() {
        if (observerCount > 0 && --observerCount == 0) {
            items.forEach { it.stopObserving() }
        }
    }

    /**
     * Stops observing whatever observers remain: the scope is released.
     */
    fun clearObservers() {
        if (observerCount > 0) {
            observerCount = 0
            items.forEach { it.stopObserving() }
        }
    }

    private fun handle(actions: List<DivAction>) {
        actionHandler.handle(actionHandlingContext, actions, source = DivActionSource.TRIGGER)
    }
}

@Composable
@Suppress("ComposableNaming")
internal fun DivTriggerStorage.onComposition() {
    DisposableEffect(this) {
        startObserving()
        onDispose {
            stopObserving()
        }
    }
}
