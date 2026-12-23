package com.yandex.div.compose.network

import io.ktor.client.engine.darwin.DarwinHttpRequestException
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.util.network.UnresolvedAddressException
import platform.Foundation.NSError
import platform.Foundation.NSURLErrorCancelled
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.NSURLErrorNetworkConnectionLost
import platform.Foundation.NSURLErrorNotConnectedToInternet
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NetworkConnectivityErrorTest {

    @Test
    fun `a wrapped connection timeout can be retried after network restoration`() {
        val error = IllegalStateException("Image request failed", ConnectTimeoutException("Timeout"))

        assertTrue(isNetworkConnectivityError(error))
    }

    @Test
    fun `an unresolved address can be retried after network restoration`() {
        assertTrue(isNetworkConnectivityError(UnresolvedAddressException()))
    }

    @Test
    fun `a wrapped Darwin offline error can be retried after network restoration`() {
        val cause = darwinError(NSURLErrorNotConnectedToInternet)
        val error = IllegalStateException("Image request failed", cause)

        assertTrue(isNetworkConnectivityError(error))
    }

    @Test
    fun `a lost Darwin connection can be retried after network restoration`() {
        assertTrue(isNetworkConnectivityError(darwinError(NSURLErrorNetworkConnectionLost)))
    }

    @Test
    fun `an offline code from another error domain does not trigger a retry`() {
        val error = darwinError(NSURLErrorNotConnectedToInternet, domain = "other")

        assertFalse(isNetworkConnectivityError(error))
    }

    @Test
    fun `a cancelled Darwin request does not trigger a retry`() {
        assertFalse(isNetworkConnectivityError(darwinError(NSURLErrorCancelled)))
    }

    @Test
    fun `a decoding failure does not trigger a retry`() {
        assertFalse(isNetworkConnectivityError(IllegalArgumentException("Invalid image")))
    }

    private fun darwinError(code: Long, domain: String? = NSURLErrorDomain) =
        DarwinHttpRequestException(NSError.errorWithDomain(domain, code, userInfo = null))
}
