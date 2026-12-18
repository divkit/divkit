package com.yandex.div.compose.images

import com.yandex.div.core.type.Url

private const val EMPTY_IMAGE_URL = "empty://"

internal fun Url.isValidImageUrl(): Boolean {
    return toString() != EMPTY_IMAGE_URL
}
