package com.yandex.div.compose.network

import coil3.network.HttpException

internal fun isNetworkConnectivityError(error: Throwable): Boolean {
    var cause: Throwable? = error
    while (cause != null) {
        if (cause is HttpException || cause.isPlatformConnectivityError()) return true
        cause = cause.cause
    }
    return false
}

internal expect fun Throwable.isPlatformConnectivityError(): Boolean
