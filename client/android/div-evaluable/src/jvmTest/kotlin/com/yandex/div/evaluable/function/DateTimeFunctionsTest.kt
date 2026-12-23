package com.yandex.div.evaluable.function

import com.yandex.div.core.datetime.TimeZone
import com.yandex.div.core.datetime.of
import com.yandex.div.core.type.DateTime
import com.yandex.div.evaluable.EvaluationContext
import com.yandex.div.evaluable.ExpressionContext
import com.yandex.div.evaluable.Function
import com.yandex.div.evaluable.builtinFunctionProvider
import org.mockito.kotlin.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail
import java.util.TimeZone as JavaTimeZone

class DateTimeFunctionsTest {

    private val evaluationContext = EvaluationContext(
        variableProvider = { null },
        storedValueProvider = { null },
        functionProvider = builtinFunctionProvider,
        warningSender = { _, message -> fail(message) },
    )
    private val expressionContext = ExpressionContext(mock())

    @Test
    fun `setHours changes the local hour at offset plus two`() {
        val timeZone = TimeZone.of("+02:00")
        val dateTime = DateTime.create(epochMillis = 0, timeZone = timeZone)

        val result = SetHours.evaluateWith(dateTime, 3L) as DateTime

        assertEquals(3_600_000L, result.epochMillis)
        assertEquals(timeZone, result.timeZone)
    }

    @Test
    fun `setHours changes the local hour at offset minus three and a half`() {
        val timeZone = TimeZone.of("-03:30")
        val dateTime = DateTime.create(epochMillis = 0, timeZone = timeZone)

        val result = SetHours.evaluateWith(dateTime, 21L) as DateTime

        assertEquals(3_600_000L, result.epochMillis)
        assertEquals(timeZone, result.timeZone)
    }

    @Test
    fun `date time string shows one hour ahead of UTC at offset plus one`() {
        val dateTime = dateTimeIn("GMT+01:00")

        val result = dateTime.toString()

        assertEquals("2026-02-26 13:00:00", result)
    }

    @Test
    fun `date time string shows two hours ahead of UTC at offset plus two`() {
        val dateTime = dateTimeIn("GMT+02:00")

        val result = dateTime.toString()

        assertEquals("2026-02-26 14:00:00", result)
    }

    @Test
    fun `formatDateAsUTC uses UTC when the date and system time zones differ`() {
        val dateTime = dateTimeIn("GMT+01:00")

        val result = withLocalTimeZone {
            FormatDateAsUTC.evaluateWith(dateTime, "YYYY.MM.dd HH:mm")
        }

        assertEquals("2026.02.26 12:00", result)
    }

    @Test
    fun `formatDateAsLocal uses the system time zone when the date has a different one`() {
        val dateTime = dateTimeIn("GMT+02:00")

        val result = withLocalTimeZone {
            FormatDateAsLocal.evaluateWith(dateTime, "YYYY.MM.dd HH:mm")
        }

        assertEquals("2026.02.26 15:00", result)
    }

    @Test
    fun `formatDateAsLocal preserves the local time when the date uses the system time zone`() {
        val dateTime = dateTimeIn(LOCAL_TIME_ZONE)

        val result = withLocalTimeZone {
            FormatDateAsLocal.evaluateWith(dateTime, "YYYY-MM-dd HH:mm:ss")
        }

        assertEquals("2026-02-26 15:00:00", result)
    }

    @Test
    fun `getTimestamp returns epoch milliseconds when the date uses a non-UTC time zone`() {
        val dateTime = dateTimeIn("GMT+01:00")

        val result = GetTimestamp.evaluateWith(dateTime)

        assertEquals(TIMESTAMP_MILLIS, result)
    }

    private fun dateTimeIn(timeZoneId: String) =
        DateTime.create(epochMillis = TIMESTAMP_MILLIS, timeZone = TimeZone.of(timeZoneId))

    private fun Function.evaluateWith(vararg args: Any): Any =
        invoke(
            evaluationContext = evaluationContext,
            expressionContext = expressionContext,
            args = args.toList(),
        )

    private fun <T> withLocalTimeZone(block: () -> T): T {
        val previousTimeZone = JavaTimeZone.getDefault()
        JavaTimeZone.setDefault(JavaTimeZone.getTimeZone(LOCAL_TIME_ZONE))
        return try {
            block()
        } finally {
            JavaTimeZone.setDefault(previousTimeZone)
        }
    }

    private companion object {
        const val TIMESTAMP_MILLIS = 1_772_107_200_000L
        const val LOCAL_TIME_ZONE = "GMT+03:00"
    }
}
