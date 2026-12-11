package com.yandex.div.core.datetime

/**
 * Formats dates the same way as `java.util.GregorianCalendar` does: dates before the Gregorian
 * cutover use the Julian calendar, and years before the common era are printed as era years.
 */
internal object DateTimeFormatter {

    private val gregorianCutover = LocalDateTime(1582, 10, 15, 0, 0, 0, 0)

    fun format(epochMillis: Long, timeZone: TimeZone): String {
        val dateTime = localDateTime(epochMillis, timeZone)
        return format(dateTime)
    }

    @Suppress("LocalVariableName")
    fun format(dateTime: LocalDateTime): String {
        val date = calendarDate(dateTime)
        val yyyy = date.yearOfEra.toString()
        val MM = date.month.toString().padStart(2, '0')
        val DD = date.day.toString().padStart(2, '0')
        val hh = date.hour.toString().padStart(2, '0')
        val mm = date.minute.toString().padStart(2, '0')
        val ss = date.second.toString().padStart(2, '0')
        return "$yyyy-$MM-$DD $hh:$mm:$ss"
    }

    @Suppress("MagicNumber")
    private fun calendarDate(gregorianDate: LocalDateTime): LocalDateTime {
        if (gregorianDate >= gregorianCutover) return gregorianDate

        // Starting the year in March puts the leap day at the end in both calendars.
        val year = gregorianDate.year.toLong() - if (gregorianDate.month <= 2) 1 else 0
        val month = (gregorianDate.month + 9) % 12
        val dayOfYear = daysBeforeMarchBasedMonth(month) + gregorianDate.day - 1

        // Gregorian 0000-03-01 is Julian 0000-03-03, two days after the Julian origin.
        val daySinceJulianOrigin = 365 * year + year.floorDiv(4) - year.floorDiv(100) +
            year.floorDiv(400) + dayOfYear + 2
        val julianYear = (4 * daySinceJulianOrigin + 3).floorDiv(1461)
        val julianDayOfYear = (daySinceJulianOrigin - (1461 * julianYear).floorDiv(4)).toInt()
        val julianMonth = (5 * julianDayOfYear + 2) / 153
        return LocalDateTime(
            year = (julianYear + (julianMonth + 2) / 12).toInt(),
            month = (julianMonth + 2) % 12 + 1,
            day = julianDayOfYear - daysBeforeMarchBasedMonth(julianMonth) + 1,
            hour = gregorianDate.hour,
            minute = gregorianDate.minute,
            second = gregorianDate.second,
            nanosecond = gregorianDate.nanosecond,
        )
    }

    @Suppress("MagicNumber")
    private fun daysBeforeMarchBasedMonth(month: Int): Int = (153 * month + 2) / 5
}
