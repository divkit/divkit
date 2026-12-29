package com.yandex.div.compose.utils

import com.yandex.div.core.network.DivNetworkClient
import com.yandex.div.core.network.DivNetworkRequest
import com.yandex.div.core.network.DivNetworkResponse
import com.yandex.div.core.network.DivNetworkResponseBody
import kotlinx.coroutines.CompletableDeferred

class TestNetworkClient : DivNetworkClient {
    private val _requests = mutableListOf<DivNetworkRequest>()
    val requests: List<DivNetworkRequest> = _requests
    val response = CompletableDeferred<DivNetworkResponse>()

    var responseCloseCount = 0
        private set

    override suspend fun execute(request: DivNetworkRequest): DivNetworkResponse {
        _requests.add(request)
        return response.await()
    }

    fun completeResponse(
        isSuccessful: Boolean = true,
        body: String? = null,
    ) {
        val responseBody = body?.let { DivNetworkResponseBody.fromBytes(it.encodeToByteArray()) }
        val responseCode = if (isSuccessful) 200 else 500
        response.complete(object : DivNetworkResponse {
            override val url = requests.lastOrNull()?.url.orEmpty()
            override val code = responseCode
            override val contentType = if (responseBody == null) null else "application/json"
            override val body = responseBody

            override fun headers(name: String): List<String> = emptyList()

            override fun close() {
                responseCloseCount++
                responseBody?.close()
            }
        })
    }
}
