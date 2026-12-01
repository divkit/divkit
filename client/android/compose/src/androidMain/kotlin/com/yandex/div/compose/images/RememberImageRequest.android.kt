package com.yandex.div.compose.images

import androidx.compose.runtime.Composable
import coil3.request.ImageRequest
import com.yandex.div.compose.di.LocalComponent

@Composable
internal fun rememberImageRequest(params: ImageRequestParams): ImageRequest {
    return rememberImageRequest(params, LocalComponent.current.imageRequestFactory)
}
