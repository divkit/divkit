package com.yandex.div.compose.images

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpRedirect
import io.ktor.client.plugins.HttpTimeout

/**
 * Creates the Ktor [HttpClient] that [KtorImageNetworkClient] loads images through on iOS.
 */
internal object ImageHttpClientFactory {

    /**
     * Creates a client on a Darwin engine of its own, configured by [configureImageLoading].
     */
    fun create(): HttpClient = HttpClient(Darwin) { configureImageLoading() }
}

/**
 * Applies the settings of image loading, which are consistent with `OkHttpClient()` that loads
 * images on Android:
 * - Redirects are followed, including the ones from HTTPS to HTTP. The Darwin engine disables
 *   the redirect handling of `NSURLSession`, so Ktor follows them: the 301, 302, 303, 307 and
 *   308 statuses, but not 300, which OkHttp follows as well.
 * - A request fails after 10 seconds without data from the server. This is the default connect,
 *   read and write timeout of OkHttp. Ktor passes it to the Darwin engine as the timeout
 *   interval of the request.
 * - Ktor does not limit the time of the whole request, the same as OkHttp.
 */
internal fun HttpClientConfig<*>.configureImageLoading() {
    install(HttpRedirect) {
        allowHttpsDowngrade = true
    }
    install(HttpTimeout) {
        socketTimeoutMillis = SOCKET_TIMEOUT_MILLIS
    }
}

private const val SOCKET_TIMEOUT_MILLIS = 10_000L
