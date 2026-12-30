package com.yandex.div.compose.images

import com.yandex.div.compose.network.NetworkRestorationController
import com.yandex.div.compose.network.NetworkRetryScheduler
import io.ktor.util.network.UnresolvedAddressException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow

internal actual class TestImageNetwork actual constructor(scope: CoroutineScope) {
    private val availability = MutableSharedFlow<Boolean>(extraBufferCapacity = 2)

    actual val retryScheduler: NetworkRetryScheduler = NetworkRestorationController(scope, availability)

    actual fun triggerNetworkAvailable() {
        check(availability.tryEmit(false))
        check(availability.tryEmit(true))
    }

    actual fun unknownHostError(): Throwable = UnresolvedAddressException()
}
