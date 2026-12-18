package com.yandex.div.core.type

import android.net.Uri

/**
 * Converts this [Url] to an Android [Uri] without changing its encoded representation.
 */
public fun Url.toAndroidUri(): Uri = Uri.parse(toString())
