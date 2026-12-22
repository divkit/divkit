package com.yandex.div.serialization

import com.yandex.div.core.annotations.ExperimentalApi
import org.json.JSONObject

/**
 * Source JSON and a deserialization result.
 * Compares source objects and successful values using `equals`.
 * Failures are equal if their sources are equal.
 */
@ExperimentalApi
class ExternalObject internal constructor(
    internal val source: JSONObject,
    private val parsed: Result<Any>,
) {
    /**
     * Returns a failed [Result] if parsing failed or the value does not match [type].
     */
    fun <T : Any> getParsedSafely(type: Class<T>): Result<T> =
        parsed.mapCatching { value ->
            type.kotlin.javaObjectType.cast(value)
        }

    inline fun <reified T : Any> getParsedSafely(): Result<T> =
        getParsedSafely(T::class.java)

    /**
     * Rethrows the original parsing error or throws [ClassCastException] on a type mismatch.
     */
    @Throws(Exception::class)
    fun <T : Any> getParsedOrThrow(type: Class<T>): T =
        getParsedSafely(type).getOrThrow()

    override fun equals(other: Any?): Boolean =
        this === other || other is ExternalObject &&
            source == other.source &&
            parsed.isSuccess == other.parsed.isSuccess &&
            parsed.getOrNull() == other.parsed.getOrNull()

    override fun hashCode(): Int {
        var hash = source.hashCode()
        hash = 31 * hash + parsed.isSuccess.hashCode()
        return 31 * hash + (parsed.getOrNull()?.hashCode() ?: 0)
    }
}
