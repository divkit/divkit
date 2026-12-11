package com.yandex.div.core.datetime

import android.os.Build
import kotlinx.datetime.toJavaZoneId
import kotlinx.datetime.TimeZone as KtxTimeZone
import java.util.TimeZone as JavaTimeZone

public actual fun TimeZone.Companion.of(id: String): TimeZone {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        KtxBackedTimeZone(KtxTimeZone.of(id))
    } else {
        JavaBackedTimeZone(TimeZoneResolver.resolve(id))
    }
}

public actual fun TimeZone.Companion.utc(): TimeZone {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        KtxBackedTimeZone(KtxTimeZone.UTC)
    } else {
        JavaBackedTimeZone(JavaTimeZone.getTimeZone("UTC"))
    }
}

public actual fun TimeZone.Companion.local(): TimeZone {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        KtxBackedTimeZone(KtxTimeZone.currentSystemDefault())
    } else {
        JavaBackedTimeZone(JavaTimeZone.getDefault())
    }
}

internal fun TimeZone.toJavaTimeZone(): JavaTimeZone {
    return if (this is JavaBackedTimeZone) {
        value.clone() as JavaTimeZone
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        JavaTimeZone.getTimeZone(toKotlinTimeZone().toJavaZoneId())
    } else {
        TimeZoneResolver.resolve(id)
    }
}

private class JavaBackedTimeZone(
    val value: JavaTimeZone
) : TimeZone {

    override val id: String
        get() = value.id
}
