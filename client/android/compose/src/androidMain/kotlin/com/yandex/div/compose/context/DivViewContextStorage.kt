package com.yandex.div.compose.context

import com.yandex.div.compose.di.DivContextScope
import com.yandex.div2.DivData
import dev.zacsweers.metro.Inject
import java.util.WeakHashMap

@DivContextScope
@Inject
internal class DivViewContextStorage {
    private val items = mutableMapOf<DivData, DivViewContext>()
    private val itemsByCardId = mutableMapOf<String, DivViewContext>()
    private val clearedGenerations = WeakHashMap<DivData, Long>()

    var clearGeneration: Long = 0
        private set

    fun wasClearedSince(data: DivData, generation: Long): Boolean =
        (clearedGenerations[data] ?: 0) > generation

    fun get(data: DivData): DivViewContext? {
        return items[data]
    }

    fun get(cardId: String): DivViewContext? {
        return itemsByCardId[cardId]
    }

    fun put(data: DivData, context: DivViewContext) {
        items[data] = context
        itemsByCardId[data.logId] = context
    }

    fun remove(data: DivData) {
        clearedGenerations[data] = ++clearGeneration
        val context = items.remove(data) ?: return
        itemsByCardId.remove(data.logId)
        context.component.tooltipController.dispose()
    }
}
