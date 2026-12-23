package com.yandex.div.compose.images

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.network.isNetworkConnectivityError

@Composable
internal fun rememberNetworkRestoringImagePainter(
    model: Any?,
    onState: ((AsyncImagePainter.State) -> Unit)? = LocalComponent.current.debugConfiguration.imagePainterStateListener,
): AsyncImagePainter = key(model) {
    val component = LocalComponent.current
    val networkRetryScheduler = component.networkRetryScheduler
    val restoration = remember(networkRetryScheduler) {
        ImageNetworkRestoration<AsyncImagePainter, AsyncImagePainter.State>(
            retries = networkRetryScheduler,
            currentInput = { it.input.value },
            currentState = { it.state.value },
            isNetworkError = { state ->
                state is AsyncImagePainter.State.Error &&
                    isNetworkConnectivityError(state.result.throwable)
            },
            restart = AsyncImagePainter::restart,
        )
    }
    restoration.beginInputUpdate()
    val painter = rememberAsyncImagePainter(
        model = model,
        imageLoader = component.imageLoader,
        onState = { state ->
            restoration.onState(state)
            onState?.invoke(state)
        },
    )
    restoration.bind(painter)
    painter
}
