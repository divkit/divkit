package com.yandex.div.compose.utils

import android.net.Uri
import com.yandex.div.core.type.Url

internal fun Url.toAndroidUri(): Uri = Uri.parse(toString())
