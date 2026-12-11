package com.yandex.div.core.datetime

import kotlinx.datetime.TimeZone as KtxTimeZone

public interface TimeZone {

    public val id: String

    public companion object
}

internal class KtxBackedTimeZone(
    val value: KtxTimeZone
) : TimeZone {

    override val id: String
        get() = value.id
}

public expect fun TimeZone.Companion.of(id: String): TimeZone

public expect fun TimeZone.Companion.utc(): TimeZone

public expect fun TimeZone.Companion.local(): TimeZone

internal fun TimeZone.toKotlinTimeZone(): KtxTimeZone {
    return if (this is KtxBackedTimeZone) {
        value
    } else {
        KtxTimeZone.of(id)
    }
}
