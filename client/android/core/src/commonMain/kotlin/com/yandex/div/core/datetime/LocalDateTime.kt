package com.yandex.div.core.datetime

import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

internal class LocalDateTime(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val minute: Int,
    val second: Int,
    val nanosecond: Int,
) : Comparable<LocalDateTime> {

    val yearOfEra: Int
        get() = if (year > 0) year else 1 - year

    override fun compareTo(other: LocalDateTime): Int = compareValuesBy(
        this, other,
        LocalDateTime::year,
        LocalDateTime::month,
        LocalDateTime::day,
        LocalDateTime::hour,
        LocalDateTime::minute,
        LocalDateTime::second,
        LocalDateTime::nanosecond,
    )
}

internal expect fun localDateTime(epochMillis: Long, timeZone: TimeZone): LocalDateTime

@OptIn(ExperimentalTime::class)
internal fun ktxLocalDateTime(epochMillis: Long, timeZone: TimeZone): LocalDateTime {
    val zone = timeZone.toKotlinTimeZone()
    val local = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(zone)
    return LocalDateTime(
        year = local.year,
        month = local.month.number,
        day = local.day,
        hour = local.hour,
        minute = local.minute,
        second = local.second,
        nanosecond = local.nanosecond,
    )
}
