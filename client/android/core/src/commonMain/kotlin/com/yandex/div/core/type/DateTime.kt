package com.yandex.div.core.type

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.datetime.DateTimeFormatter
import com.yandex.div.core.datetime.TimeZone
import com.yandex.div.core.datetime.local
import com.yandex.div.core.datetime.utc
import kotlin.jvm.JvmStatic

public class DateTime private constructor(
    public val epochMillis: Long,
    public val timeZone: TimeZone,
) : Comparable<DateTime> {

    @InternalApi
    public fun withEpochMillis(epochMillis: Long): DateTime = DateTime(epochMillis, timeZone)

    override fun toString(): String {
        return DateTimeFormatter.format(epochMillis, timeZone)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) {
            return true
        }

        if (other !is DateTime) {
            return false
        }

        return epochMillis == other.epochMillis
    }

    override fun hashCode(): Int {
        return epochMillis.hashCode()
    }

    override fun compareTo(other: DateTime): Int {
        return epochMillis.compareTo(other.epochMillis)
    }

    public companion object {

        @JvmStatic
        public fun create(epochMillis: Long): DateTime = DateTime(epochMillis, TimeZone.utc())

        @JvmStatic
        public fun create(epochMillis: Long, timeZone: TimeZone): DateTime = DateTime(epochMillis, timeZone)

        @InternalApi
        public fun createLocal(epochMillis: Long): DateTime = DateTime(epochMillis, TimeZone.local())
    }
}
