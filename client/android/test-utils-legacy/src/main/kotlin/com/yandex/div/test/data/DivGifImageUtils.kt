package com.yandex.div.test.data

import androidx.core.net.toUri
import com.yandex.div2.Div
import com.yandex.div2.DivGifImage

public fun gifImage(
    url: String? = null,
    preloadRequired: Boolean = false,
    previewUrl: String? = null,
): Div.GifImage = Div.GifImage(
    DivGifImage(
        gifUrl = url?.let { constant(it.toUri()) },
        preloadRequired = constant(preloadRequired),
        previewUrl = previewUrl?.let { constant(it.toUri()) },
    )
)
