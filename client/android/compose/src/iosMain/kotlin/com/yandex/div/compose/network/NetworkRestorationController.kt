package com.yandex.div.compose.network

import com.yandex.div.compose.di.DivContextScope
import com.yandex.div.compose.di.Names
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch

/**
 * Shares one network path subscription per DivContext and retries only consumers waiting after
 * an error. Subscribes on the first pending retry, and again after a subscription that ended.
 *
 * Retries run when the network becomes available after being unavailable. The availability
 * reported at subscription time is only a baseline, and path updates that keep the network
 * available are ignored.
 *
 * The subscription is collected in the main coroutine scope, so retries run on the main thread
 * and the subscription ends when that scope is cancelled. With a scope that is never cancelled
 * it lives as long as the process.
 *
 * Must be used from the main thread.
 */
@DivContextScope
internal class NetworkRestorationController(
    private val mainCoroutineScope: CoroutineScope,
    private val networkAvailability: Flow<Boolean>,
) : NetworkRetryScheduler {

    @Inject
    constructor(
        @Named(Names.MAIN_COROUTINE_SCOPE)
        mainCoroutineScope: CoroutineScope,
    ) : this(mainCoroutineScope, networkPathAvailability())

    private val pendingRetries = PendingNetworkRetries()

    private var isObserving = false

    override fun addPendingRetry(retry: () -> Unit) {
        pendingRetries.addPendingRetry(retry)
        startObservingNetwork()
    }

    override fun removePendingRetry(retry: () -> Unit) {
        pendingRetries.removePendingRetry(retry)
    }

    private fun startObservingNetwork() {
        if (isObserving) {
            return
        }

        isObserving = true
        mainCoroutineScope.launch {
            networkAvailability
                .distinctUntilChanged()
                // The first value is the state at subscription time, not a restoration.
                .drop(1)
                // A source that could not subscribe completes: let the next retry subscribe.
                .onCompletion { isObserving = false }
                .collect { isAvailable ->
                    if (isAvailable) pendingRetries.runPending()
                }
        }
    }
}
