package com.yandex.div.compose.images

import coil3.Uri
import coil3.toUri
import com.yandex.div.core.type.Url

private const val EMPTY_IMAGE_URL = "empty://"

internal fun Url.isValidImageUrl(): Boolean {
    return toString() != EMPTY_IMAGE_URL
}

internal fun Url.toCoilUri(): Uri = toString().toCoilUri()

/**
 * Converts the [Url] string to a Coil [Uri] and does not throw if the URL is malformed.
 *
 * [toUri] throws before Coil 3.6.0 if there is no `//` right after the scheme and `://` occurs
 * further on, as in `data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg'/%3E`. Such a URL
 * is not parsed: everything after the scheme becomes the path.
 */
internal fun String.toCoilUri(): Uri {
    return try {
        toUri()
    } catch (_: IndexOutOfBoundsException) {
        Uri(scheme = substringBefore(':'), path = substringAfter(':'))
    }
}
