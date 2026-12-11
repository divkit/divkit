@file:JvmName("DateTimeOperationsJvm")

package com.yandex.div.evaluable.function

import com.yandex.div.core.type.DateTime
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal actual fun formatDateTime(dateTime: DateTime, pattern: String, local: Boolean, localeTag: String?): String {
    val locale = if (localeTag == null) Locale.getDefault() else Locale.Builder().setLanguageTag(localeTag).build()
    val formatter = SimpleDateFormat(pattern, locale)
    formatter.timeZone = if (local) TimeZone.getDefault() else TimeZone.getTimeZone("UTC")
    return formatter.format(Date(dateTime.epochMillis))
}
