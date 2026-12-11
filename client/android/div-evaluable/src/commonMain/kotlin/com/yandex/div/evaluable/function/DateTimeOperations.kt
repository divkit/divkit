@file:JvmName("DateTimeOperations")

package com.yandex.div.evaluable.function

import com.yandex.div.core.type.DateTime
import kotlin.jvm.JvmName

internal const val MILLIS_PER_SECOND = 1000L

internal expect fun formatDateTime(dateTime: DateTime, pattern: String, local: Boolean, localeTag: String?): String
