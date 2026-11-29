package com.yandex.div.compose.network

internal interface NetworkRetryScheduler {
    fun addPendingRetry(retry: () -> Unit)
    fun removePendingRetry(retry: () -> Unit)
}

/** Retries only consumers still waiting when a network restoration batch is dispatched. */
internal class PendingNetworkRetries : NetworkRetryScheduler {
    private val pendingRetries = mutableMapOf<() -> Unit, Any>()

    override fun addPendingRetry(retry: () -> Unit) {
        pendingRetries.getOrPut(retry) { Any() }
    }

    override fun removePendingRetry(retry: () -> Unit) {
        pendingRetries.remove(retry)
    }

    fun runPending() {
        pendingRetries.toList().forEach { (retry, token) ->
            // Another retry may have replaced this consumer's pending attempt.
            if (pendingRetries[retry] !== token) {
                return@forEach
            }
            pendingRetries.remove(retry)
            retry()
        }
    }
}
