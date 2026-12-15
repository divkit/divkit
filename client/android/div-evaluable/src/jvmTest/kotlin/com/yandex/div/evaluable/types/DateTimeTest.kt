package com.yandex.div.evaluable.types

import com.yandex.div.core.datetime.TimeZone
import com.yandex.div.core.datetime.local
import com.yandex.div.core.datetime.of
import com.yandex.div.core.type.DateTime
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Tests for [DateTime].
 */
class DateTimeTest {
    @Test
    fun `dates compared by timestamp in UTC timezone`() {
        val utcPlus2 = DateTime.create(0, TimeZone.of("GMT+02:00"))
        val utcPlus1 = DateTime.create(0, TimeZone.of("GMT+01:00"))
        assertEquals(0, utcPlus2.compareTo(utcPlus1))
    }

    @Test
    fun `dates equality`() {
        assertEquals(
            DateTime.create(101010, TimeZone.local()),
            DateTime.create(101010, TimeZone.local()),
        )
    }

    @Test
    fun `string representation does not include timezone in it`() {
        val dateTime = DateTime.create(epochMillis = 5000)
        assertEquals("1970-01-01 00:00:05", dateTime.toString())
    }
}
