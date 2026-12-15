package com.yandex.div.evaluable.types

import com.yandex.div.core.type.Url

internal actual fun isValidUrl(urlString: String): Boolean =
    try {
        Url.create(urlString)
        true
    } catch (_: IllegalArgumentException) {
        false
    }
