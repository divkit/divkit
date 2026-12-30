package com.yandex.div.compose.images

import android.content.Context
import android.net.ConnectivityManager
import androidx.test.core.app.ApplicationProvider
import com.yandex.div.compose.network.NetworkRestorationController
import com.yandex.div.compose.network.NetworkRetryScheduler
import kotlinx.coroutines.CoroutineScope
import org.robolectric.Shadows
import org.robolectric.shadows.ShadowNetwork
import java.net.UnknownHostException

internal actual class TestImageNetwork actual constructor(scope: CoroutineScope) {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private val shadowConnectivityManager = Shadows.shadowOf(
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    )

    actual val retryScheduler: NetworkRetryScheduler = NetworkRestorationController(context, scope)

    actual fun triggerNetworkAvailable() {
        val network = ShadowNetwork.newInstance(1)
        shadowConnectivityManager.networkCallbacks.toList().forEach { callback ->
            callback.onAvailable(network)
        }
    }

    actual fun unknownHostError(): Throwable = UnknownHostException("offline")
}
