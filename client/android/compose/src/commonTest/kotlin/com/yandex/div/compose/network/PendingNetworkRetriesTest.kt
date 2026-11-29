package com.yandex.div.compose.network

import kotlin.test.Test
import kotlin.test.assertEquals

class PendingNetworkRetriesTest {

    private val retries = PendingNetworkRetries()
    private var calls = 0
    private val retry: () -> Unit = { calls++ }

    @Test
    fun `dispatches a registered callback only once`() {
        retries.addPendingRetry(retry)
        retries.addPendingRetry(retry)

        retries.runPending()
        retries.runPending()

        assertEquals(1, calls)
    }

    @Test
    fun `skips a callback cancelled by an earlier retry`() {
        retries.addPendingRetry { retries.removePendingRetry(retry) }
        retries.addPendingRetry(retry)

        retries.runPending()

        assertEquals(0, calls)
    }

    @Test
    fun `skips a replaced attempt until the next network event`() {
        retries.addPendingRetry {
            retries.removePendingRetry(retry)
            retries.addPendingRetry(retry)
        }
        retries.addPendingRetry(retry)

        retries.runPending()
        assertEquals(0, calls)

        retries.runPending()
        assertEquals(1, calls)
    }

    @Test
    fun `keeps a synchronous failure for the next network event`() {
        val retryAgain = object : () -> Unit {
            override fun invoke() {
                calls++
                retries.addPendingRetry(this)
            }
        }
        retries.addPendingRetry(retryAgain)

        retries.runPending()
        assertEquals(1, calls)

        retries.runPending()
        assertEquals(2, calls)
    }
}
