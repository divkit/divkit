package com.yandex.div.compose.async

import com.yandex.div.compose.di.DivContextScope
import com.yandex.div.model.DivData
import dev.zacsweers.metro.Inject
import java.util.WeakHashMap

/**
 * Tracks which cards were cleared while a binding was waiting for its provider to return [DivData].
 * Weak keys allow cleared cards to be collected.
 */
@DivContextScope
@Inject
internal class AsyncDivViewBindingStorage {
    private val clearedGenerations = WeakHashMap<DivData, Long>()

    var clearGeneration: Long = 0
        private set

    fun wasClearedSince(data: DivData, generation: Long): Boolean =
        (clearedGenerations[data] ?: 0) > generation

    fun invalidate(data: DivData) {
        clearedGenerations[data] = ++clearGeneration
    }
}
