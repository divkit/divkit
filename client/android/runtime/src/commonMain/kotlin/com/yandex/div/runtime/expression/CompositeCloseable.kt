package com.yandex.div.runtime.expression

internal val NoOpCloseable = AutoCloseable { }

/** Aggregation of multiple subscriptions to be closed at one time. */
internal class CompositeCloseable : AutoCloseable {

    private val closeables = mutableListOf<AutoCloseable>()
    private var closed = false

    fun add(closeable: AutoCloseable) {
        if (closed) {
            closeable.close()
        } else if (closeable !== NoOpCloseable) {
            closeables += closeable
        }
    }

    @Suppress("TooGenericExceptionCaught")
    override fun close() {
        if (closed) return
        closed = true
        var failure: Throwable? = null
        closeables.forEach { closeable ->
            try {
                closeable.close()
            } catch (e: Throwable) {
                val previous = failure
                if (previous == null) {
                    failure = e
                } else {
                    if (previous !== e) previous.addSuppressed(e)
                }
            }
        }
        closeables.clear()
        failure?.let { throw it }
    }
}

@Suppress("TooGenericExceptionCaught")
internal inline fun collectSubscriptions(block: CompositeCloseable.() -> Unit): AutoCloseable {
    val subscriptions = CompositeCloseable()
    try {
        subscriptions.block()
        return subscriptions
    } catch (e: Throwable) {
        val closingExceptions = runCatching { subscriptions.close() }.exceptionOrNull()
        closingExceptions?.takeIf { it !== e }?.let(e::addSuppressed)
        throw e
    }
}
