package com.yandex.div.compose.images

import com.yandex.div.compose.network.NetworkRetryScheduler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImageNetworkRestorationCommonTest {

    private val target = Target()
    private var pendingRetry: (() -> Unit)? = null
    private val retries = object : NetworkRetryScheduler {
        override fun addPendingRetry(retry: () -> Unit) {
            pendingRetry = retry
        }

        override fun removePendingRetry(retry: () -> Unit) {
            if (pendingRetry === retry) {
                pendingRetry = null
            }
        }
    }

    private val restoration = ImageNetworkRestoration<Target, State>(
        retries = retries,
        currentInput = { it.input },
        currentState = { it.state },
        isNetworkError = { it == State.NETWORK_ERROR },
        restart = { it.restarts++ },
    )

    @Test
    fun `ignores a non-network failure`() {
        start()
        publish(State.OTHER_ERROR)

        assertNull(pendingRetry)
    }

    @Test
    fun `queues an initial network failure after entering composition`() {
        target.state = State.NETWORK_ERROR
        restoration.beginInputUpdate()
        restoration.bind(target)

        assertNull(pendingRetry)

        restoration.onRemembered()
        networkAvailable()

        assertEquals(1, target.restarts)
    }

    @Test
    fun `waits for the new input after a synchronous network failure`() {
        start()
        restoration.beginInputUpdate()
        publish(State.NETWORK_ERROR)

        assertNull(pendingRetry)

        target.input = Input("replacement")
        restoration.bind(target)
        networkAvailable()

        assertEquals(1, target.restarts)
    }

    @Test
    fun `cancels a pending retry when the request changes`() {
        start()
        publish(State.NETWORK_ERROR)

        restoration.beginInputUpdate()
        target.input = Input("replacement")
        restoration.bind(target)

        assertNull(pendingRetry)
    }

    @Test
    fun `does not retry a different input with an equal value`() {
        start()
        publish(State.NETWORK_ERROR)

        target.input = target.input.copy()
        networkAvailable()

        assertEquals(0, target.restarts)
    }

    @Test
    fun `does not retry a failure that the target has replaced`() {
        start()
        publish(State.NETWORK_ERROR)

        target.state = State.SUCCESS
        networkAvailable()

        assertEquals(0, target.restarts)
    }

    @Test
    fun `success cancels the previously queued failure`() {
        start()
        publish(State.NETWORK_ERROR)
        publish(State.SUCCESS)

        assertNull(pendingRetry)
    }

    @Test
    fun `consumes a pending retry until the next network failure`() {
        start()
        publish(State.NETWORK_ERROR)

        networkAvailable()
        networkAvailable()
        assertEquals(1, target.restarts)

        publish(State.NETWORK_ERROR)
        networkAvailable()
        assertEquals(2, target.restarts)
    }

    @Test
    fun `removes the pending retry when the target leaves composition`() {
        start()
        publish(State.NETWORK_ERROR)

        restoration.onForgotten()

        assertNull(pendingRetry)
    }

    private fun start() {
        restoration.beginInputUpdate()
        restoration.bind(target)
        restoration.onRemembered()
    }

    private fun publish(state: State) {
        target.state = state
        restoration.onState(state)
    }

    private fun networkAvailable() {
        val retry = pendingRetry
        pendingRetry = null
        retry?.invoke()
    }

    private data class Input(val name: String)

    private enum class State {
        LOADING, NETWORK_ERROR, OTHER_ERROR, SUCCESS
    }

    private class Target(
        var input: Input = Input("initial"),
        var state: State = State.LOADING,
        var restarts: Int = 0,
    )
}
