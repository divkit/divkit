package com.yandex.div.compose.network

import io.ktor.client.engine.darwin.DarwinHttpRequestException
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.util.network.UnresolvedAddressException
import platform.Foundation.NSError
import platform.Foundation.NSURLErrorCannotConnectToHost
import platform.Foundation.NSURLErrorCannotFindHost
import platform.Foundation.NSURLErrorDNSLookupFailed
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.NSURLErrorNetworkConnectionLost
import platform.Foundation.NSURLErrorNotConnectedToInternet
import platform.Foundation.NSURLErrorTimedOut

internal actual fun Throwable.isPlatformConnectivityError(): Boolean {
    return when (this) {
        is DarwinHttpRequestException -> origin.isConnectivityError()
        is UnresolvedAddressException, is ConnectTimeoutException,
        is SocketTimeoutException, is HttpRequestTimeoutException -> true
        else -> false
    }
}

private fun NSError.isConnectivityError(): Boolean {
    if (domain != NSURLErrorDomain) return false
    return when (code) {
        NSURLErrorNotConnectedToInternet,
        NSURLErrorNetworkConnectionLost,
        NSURLErrorCannotFindHost,
        NSURLErrorCannotConnectToHost,
        NSURLErrorDNSLookupFailed,
        NSURLErrorTimedOut -> true
        else -> false
    }
}
