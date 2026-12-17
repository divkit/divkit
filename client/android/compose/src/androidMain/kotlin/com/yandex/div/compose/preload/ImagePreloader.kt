package com.yandex.div.compose.preload

import com.yandex.div.model.Div
import com.yandex.div.runtime.expression.ExpressionResolver

internal interface ImagePreloader {
    suspend fun preloadImages(
        div: Div,
        resolver: ExpressionResolver,
        downloadAll: Boolean = false,
    ): PreloadResult
}
