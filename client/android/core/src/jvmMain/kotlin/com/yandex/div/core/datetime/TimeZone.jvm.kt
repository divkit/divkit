package com.yandex.div.core.datetime

import kotlinx.datetime.TimeZone as KtxTimeZone

public actual fun TimeZone.Companion.of(id: String): TimeZone {
    return KtxBackedTimeZone(KtxTimeZone.of(id))
}

public actual fun TimeZone.Companion.utc(): TimeZone {
    return KtxBackedTimeZone(KtxTimeZone.UTC)
}

public actual fun TimeZone.Companion.local(): TimeZone {
    return KtxBackedTimeZone(KtxTimeZone.currentSystemDefault())
}
