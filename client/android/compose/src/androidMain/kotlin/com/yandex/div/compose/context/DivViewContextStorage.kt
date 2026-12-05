package com.yandex.div.compose.context

import com.yandex.div.compose.di.DivContextScope
import com.yandex.div2.DivData
import dev.zacsweers.metro.Inject
import java.util.WeakHashMap

@DivContextScope
@Inject
internal class DivViewContextStorage {
    private val items = mutableMapOf<DivData, DivViewContext>()
    private val composedByCardId = mutableMapOf<String, MutableList<DivViewContext>>()
    private val clearedGenerations = WeakHashMap<DivData, Long>()

    var clearGeneration: Long = 0
        private set

    fun wasClearedSince(data: DivData, generation: Long): Boolean =
        (clearedGenerations[data] ?: 0) > generation

    fun get(data: DivData): DivViewContext? {
        return items[data]
    }

    /** Returns the most recently composed context of [cardId] that is not cleared yet. */
    fun get(cardId: String): DivViewContext? {
        return composedByCardId[cardId]?.lastOrNull()
    }

    fun put(data: DivData, context: DivViewContext) {
        items[data] = context
    }

    /**
     * Binds [context] to its card id. A context created for preloading or patching is not
     * reachable by card id until it enters a composition.
     */
    fun onComposed(context: DivViewContext) {
        val contexts = composedByCardId.getOrPut(context.component.data.logId) { mutableListOf() }
        contexts.remove(context)
        contexts += context
    }

    fun remove(data: DivData) {
        clearedGenerations[data] = ++clearGeneration
        val context = items.remove(data) ?: return
        composedByCardId[data.logId]?.let { contexts ->
            contexts.remove(context)
            if (contexts.isEmpty()) {
                composedByCardId.remove(data.logId)
            }
        }
        context.component.tooltipController.dispose()
        context.component.cardVariableController.release()
    }
}
