package com.yandex.div.core.datetime

import android.icu.text.TimeZoneFormat
import kotlinx.datetime.IllegalTimeZoneException
import java.text.ParsePosition
import java.util.Locale
import java.util.SimpleTimeZone
import kotlin.time.Duration.Companion.hours
import java.util.TimeZone as JavaTimeZone

internal object TimeZoneResolver {

    private val maxOffsetMillis = 18.hours.inWholeMilliseconds.toInt()
    private val offsetPrefixes = setOf("", "GMT", "UTC", "UT")

    fun resolve(id: String): JavaTimeZone {
        if (id == "UT" || id.equals("Z", ignoreCase = true)) {
            return JavaTimeZone.getTimeZone("UTC")
        }

        val javaZone = JavaTimeZone.getTimeZone(id)
        // java.util.TimeZone returns GMT for unknown IDs.
        val zone = if (javaZone.id == "GMT" && id != "GMT") parseFixedOffsetTimeZone(id) else javaZone
        if (zone == null || zone.rawOffset !in -maxOffsetMillis..maxOffsetMillis) {
            throw IllegalTimeZoneException("Invalid time zone ID: $id")
        }
        return zone
    }

    private fun parseFixedOffsetTimeZone(id: String): JavaTimeZone? {
        val start = id.indexOfFirst { it == '+' || it == '-' }
        if (start < 0 || id.substring(0, start) !in offsetPrefixes) return null

        val position = ParsePosition(start)
        val format = TimeZoneFormat.getInstance(Locale.ROOT)
        val offset = format.parseOffsetISO8601(id, position)
        if (position.index != id.length) return null
        return SimpleTimeZone(offset, format.formatOffsetLocalizedGMT(offset))
    }
}
