package com.yandex.div.compose.visibility

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal open class VisibilityTransitionRegistry<Key, Visibility>(
    private val visible: Visibility,
    private val gone: Visibility,
) {
    private val states = mutableMapOf<Key, VisibilityTransitionState<Visibility>>()

    fun get(data: Key, initialVisibility: Visibility): VisibilityTransitionState<Visibility> =
        states.getOrPut(data) { VisibilityTransitionState(initialVisibility, visible, gone) }

    fun alias(original: Key, updated: Key) {
        states[original]?.let { states[updated] = it }
    }

    fun retain(keys: Set<Key>) {
        states.keys.retainAll(keys)
    }

    fun remove(keys: Set<Key>) {
        states.keys.removeAll(keys)
    }
}

internal class VisibilityTransitionState<Visibility>(
    initialVisibility: Visibility,
    private val visible: Visibility,
    private val gone: Visibility,
) {
    var renderedVisibility by mutableStateOf(initialVisibility)
    private var attachmentCount by mutableIntStateOf(0)
    private var observerCount = 0

    val isAttached: Boolean get() = attachmentCount > 0

    /**
     * Whether a composition keeps [renderedVisibility] up to date. A value left by a disposed
     * composition does not describe what the next one renders.
     */
    val isObserved: Boolean get() = observerCount > 0

    fun startObserving(visibility: Visibility) {
        if (observerCount++ == 0) renderedVisibility = visibility
    }

    fun stopObserving() {
        observerCount--
    }

    fun attach(visibility: Visibility) {
        startObserving(visibility)
        attachmentCount++
    }

    fun detach() {
        attachmentCount--
        stopObserving()
    }

    fun renderedVisibility(requestedVisibility: Visibility): Visibility =
        if (requestedVisibility == gone && isAttached && renderedVisibility == visible) {
            visible
        } else {
            requestedVisibility
        }
}
