package com.yandex.div.test.model

import com.yandex.div.core.type.Url
import com.yandex.div.model.Div
import com.yandex.div.model.DivGifImage

public fun gifImage(
    url: String? = null,
    preloadRequired: Boolean = false
): Div.GifImage = Div.GifImage(
    DivGifImage(
        gifUrl = url?.let { constant(Url.createUnchecked(it)) },
        preloadRequired = constant(preloadRequired)
    )
)
