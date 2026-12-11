package com.yandex.div.core.datetime

internal actual fun localDateTime(epochMillis: Long, timeZone: TimeZone): LocalDateTime {
    return ktxLocalDateTime(epochMillis, timeZone)
}
