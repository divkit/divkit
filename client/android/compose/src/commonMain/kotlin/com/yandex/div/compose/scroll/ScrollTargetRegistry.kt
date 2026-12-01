package com.yandex.div.compose.scroll

/**
 * Keeps all currently composed targets for each id.
 * Callers decide how to handle a missing or ambiguous target.
 */
internal open class ScrollTargetRegistry<Target> {

    private val targets = mutableMapOf<String, MutableSet<Target>>()

    fun register(id: String, target: Target) {
        targets.getOrPut(id) { mutableSetOf() }.add(target)
    }

    fun unregister(id: String, target: Target) {
        targets[id]?.let {
            it.remove(target)
            if (it.isEmpty()) targets.remove(id)
        }
    }

    fun get(id: String): Set<Target> = targets[id].orEmpty()
}
