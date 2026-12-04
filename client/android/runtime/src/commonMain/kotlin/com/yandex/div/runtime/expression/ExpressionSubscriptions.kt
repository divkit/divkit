package com.yandex.div.runtime.expression

/** Shares one source observer per variable name across subscriptions. */
internal class ExpressionSubscriptions(
    private val scope: ExpressionScope,
) : AutoCloseable {

    private val observations = mutableMapOf<String, Observation>()
    private var closed = false

    @Suppress("TooGenericExceptionCaught")
    fun observe(variableNames: List<String>, callback: () -> Unit): AutoCloseable {
        if (closed || variableNames.isEmpty()) return NoOpCloseable
        val group = CompositeCloseable()
        try {
            variableNames.distinct().forEach { name ->
                if (closed) return@forEach
                val observation = observations.getOrPut(name) { Observation(name) }
                group.add(observation.add(callback))
                observation.start()
            }
            return group
        } catch (e: Throwable) {
            runCatching { group.close() }.exceptionOrNull()?.takeIf { it !== e }?.let(e::addSuppressed)
            throw e
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        val group = CompositeCloseable()
        observations.values.forEach(group::add)
        group.close()
    }

    private inner class Observation(private val name: String) : AutoCloseable {
        private val callbacks = mutableMapOf<() -> Unit, Int>()
        private var started = false
        private var subscription: AutoCloseable? = null

        fun add(callback: () -> Unit): AutoCloseable {
            callbacks[callback] = (callbacks[callback] ?: 0) + 1
            return AutoCloseable {
                val count = callbacks[callback] ?: return@AutoCloseable
                if (count > 1) callbacks[callback] = count - 1 else callbacks.remove(callback)
                if (callbacks.isEmpty()) close()
            }
        }

        @Suppress("TooGenericExceptionCaught")
        fun start() {
            if (started) return
            started = true
            try {
                val newSubscription = scope.observe(name) {
                    callbacks.keys.toList().forEach { if (it in callbacks) it() }
                }
                if (observations[name] === this) subscription = newSubscription else newSubscription.close()
            } catch (e: Throwable) {
                runCatching { close() }.exceptionOrNull()?.takeIf { it !== e }?.let(e::addSuppressed)
                throw e
            }
        }

        override fun close() {
            if (observations[name] !== this) return
            observations.remove(name)
            callbacks.clear()
            subscription?.close()
            subscription = null
        }
    }
}
