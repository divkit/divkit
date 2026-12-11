package com.yandex.div.core.type

import com.yandex.div.core.datetime.TimeZone
import com.yandex.div.core.datetime.of
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import java.util.TimeZone as JavaTimeZone

class DateTimeFormattingTest {

    @Test
    fun `explicit time zone retains historical offset`() {
        val epochMillis = Instant.parse("1850-01-01T00:00:00Z").toEpochMilli()
        val dateTime = DateTime.create(epochMillis, TimeZone.of("Europe/Paris"))

        assertEquals("1850-01-01 00:09:21", dateTime.toString())
    }

    @Test
    fun `local date retains the system time zone at creation`() {
        val previousTimeZone = JavaTimeZone.getDefault()
        val dateTime = try {
            JavaTimeZone.setDefault(JavaTimeZone.getTimeZone("GMT+02:30"))
            DateTime.createLocal(0)
        } finally {
            JavaTimeZone.setDefault(previousTimeZone)
        }

        assertEquals("1970-01-01 02:30:00", dateTime.toString())
    }
}
