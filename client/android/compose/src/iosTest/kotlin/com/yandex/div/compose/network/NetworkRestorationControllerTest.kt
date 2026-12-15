package com.yandex.div.compose.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlin.test.Test
import kotlin.test.assertEquals

class NetworkRestorationControllerTest {

    private val networkAvailability = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)
    private val coroutineScope = CoroutineScope(Dispatchers.Unconfined)
    private val controller = NetworkRestorationController(coroutineScope, networkAvailability)
    private val retried = mutableListOf<String>()
    private val firstRetry: () -> Unit = { retried.add("first") }
    private val secondRetry: () -> Unit = { retried.add("second") }

    @Test
    fun `does not retry on the availability reported at subscription`() {
        controller.addPendingRetry(firstRetry)

        reportAvailability(true)

        assertEquals(emptyList(), retried)
    }

    @Test
    fun `does not retry on an update that keeps the network available`() {
        controller.addPendingRetry(firstRetry)
        reportAvailability(true)

        reportAvailability(true)

        assertEquals(emptyList(), retried)
    }

    @Test
    fun `does not retry when the network is lost`() {
        controller.addPendingRetry(firstRetry)
        reportAvailability(true)

        reportAvailability(false)

        assertEquals(emptyList(), retried)
    }

    @Test
    fun `retries when the network is restored`() {
        controller.addPendingRetry(firstRetry)
        reportAvailability(false)

        reportAvailability(true)

        assertEquals(listOf("first"), retried)
    }

    @Test
    fun `retries again after another loss and restoration`() {
        controller.addPendingRetry(firstRetry)
        reportAvailability(true)
        reportAvailability(false)
        reportAvailability(true)
        controller.addPendingRetry(firstRetry)

        reportAvailability(false)
        reportAvailability(true)

        assertEquals(listOf("first", "first"), retried)
    }

    @Test
    fun `does not retry a removed consumer`() {
        controller.addPendingRetry(firstRetry)
        controller.addPendingRetry(secondRetry)
        controller.removePendingRetry(firstRetry)
        reportAvailability(false)

        reportAvailability(true)

        assertEquals(listOf("second"), retried)
    }

    @Test
    fun `subscribes once on the first pending retry`() {
        assertEquals(0, networkAvailability.subscriptionCount.value)

        controller.addPendingRetry(firstRetry)
        controller.addPendingRetry(secondRetry)

        assertEquals(1, networkAvailability.subscriptionCount.value)
    }

    @Test
    fun `subscribes again after a subscription that ended without values`() {
        var subscriptions = 0
        val endingOnce = flow {
            if (subscriptions++ > 0) emitAll(networkAvailability)
        }
        val controller = NetworkRestorationController(coroutineScope, endingOnce)
        controller.addPendingRetry(firstRetry)

        controller.addPendingRetry(secondRetry)
        reportAvailability(false)
        reportAvailability(true)

        assertEquals(listOf("first", "second"), retried)
    }

    @Test
    fun `unsubscribes when the main scope is cancelled`() {
        controller.addPendingRetry(firstRetry)

        coroutineScope.cancel()

        assertEquals(0, networkAvailability.subscriptionCount.value)
    }

    private fun reportAvailability(isAvailable: Boolean) {
        check(networkAvailability.tryEmit(isAvailable))
    }
}
