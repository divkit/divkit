package com.yandex.div.core.datetime

import android.os.Build
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar

internal actual fun localDateTime(epochMillis: Long, timeZone: TimeZone): LocalDateTime {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        return ktxLocalDateTime(epochMillis, timeZone)
    }

    val calendar = GregorianCalendar(timeZone.toJavaTimeZone())
    calendar.gregorianChange = Date(Long.MIN_VALUE)
    calendar.timeInMillis = epochMillis
    val yearOfEra = calendar.get(Calendar.YEAR)
    val year = if (calendar.get(Calendar.ERA) == GregorianCalendar.BC) {
        1 - yearOfEra
    } else {
        yearOfEra
    }

    return LocalDateTime(
        year = year,
        month = calendar.get(Calendar.MONTH) + 1,
        day = calendar.get(Calendar.DAY_OF_MONTH),
        hour = calendar.get(Calendar.HOUR_OF_DAY),
        minute = calendar.get(Calendar.MINUTE),
        second = calendar.get(Calendar.SECOND),
        nanosecond = calendar.get(Calendar.MILLISECOND) * 1_000_000,
    )
}
