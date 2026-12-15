package com.yandex.div.evaluable.types

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.type.Url

/**
 * Preserves platform-specific URL validation for expressions and property setters.
 */
@InternalApi
@Throws(IllegalArgumentException::class)
public fun Url.Companion.createForExpression(urlString: String): Url {
    if (isValidUrl(urlString)) return createUnchecked(urlString)
    throw IllegalArgumentException("Invalid url $urlString")
}

internal expect fun isValidUrl(urlString: String): Boolean
