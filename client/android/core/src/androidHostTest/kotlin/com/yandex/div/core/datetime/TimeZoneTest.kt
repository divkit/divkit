package com.yandex.div.core.datetime

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import java.util.TimeZone as JavaTimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 25, 26], manifest = Config.NONE)
class TimeZoneTest {

    @Test
    @Config(sdk = [26])
    fun `bare offset follows the platform ZoneId conversion`() {
        assertMatchesPlatformConversion("+02:00")
    }

    @Test
    @Config(sdk = [26])
    fun `UTC-prefixed offset follows the platform ZoneId conversion`() {
        assertMatchesPlatformConversion("UTC+02:00")
    }

    @Test
    @Config(sdk = [26])
    fun `offset with seconds follows the platform ZoneId conversion`() {
        assertMatchesPlatformConversion("+02:00:30")
    }

    @Test
    fun `java time zone resolves a custom time zone by region id`() {
        val zone = object : TimeZone {
            override val id = "Europe/Paris"
        }

        assertEquals(zone.id, zone.toJavaTimeZone().id)
    }

    private fun assertMatchesPlatformConversion(id: String) {
        val expected = JavaTimeZone.getTimeZone(ZoneId.of(id))
        val actual = TimeZone.of(id).toJavaTimeZone()

        assertEquals(expected.id, actual.id, id)
        assertEquals(expected.rawOffset, actual.rawOffset, id)
    }
}
