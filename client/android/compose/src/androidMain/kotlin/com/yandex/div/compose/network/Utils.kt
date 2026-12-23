package com.yandex.div.compose.network

import java.io.InterruptedIOException
import java.net.SocketException
import java.net.UnknownHostException

internal actual fun Throwable.isPlatformConnectivityError(): Boolean =
    this is UnknownHostException || this is SocketException || this is InterruptedIOException
