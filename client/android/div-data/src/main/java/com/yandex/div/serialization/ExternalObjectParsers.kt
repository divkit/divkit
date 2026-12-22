package com.yandex.div.serialization

import com.yandex.div.json.ParsingErrorLogger
import org.json.JSONObject
import java.util.concurrent.CancellationException

internal class ExternalObjectParsers private constructor(
    private val entries: List<Entry<*>>,
) {
    constructor() : this(emptyList())

    val isEmpty: Boolean get() = entries.isEmpty()

    fun <T : Any> withParser(
        matcher: ExternalObjectMatcher<T>,
        parser: Deserializer<JSONObject, T>,
        logger: ParsingErrorLogger,
    ): ExternalObjectParsers {
        if (entries.any { it.matcher === matcher }) {
            logger.logError(IllegalStateException("This external object matcher is already registered"))
            return this
        }
        return ExternalObjectParsers(entries + Entry(matcher, parser))
    }

    fun parse(
        context: ParsingContext,
        parent: Any,
        externalObjectKey: String,
        externalObject: JSONObject?,
    ): ExternalObject? {
        if (externalObject == null) return null
        for (entry in entries) {
            entry.parse(context, parent, externalObjectKey, externalObject)?.let { return it }
        }
        return null
    }

    private class Entry<T : Any>(
        val matcher: ExternalObjectMatcher<T>,
        val parser: Deserializer<JSONObject, T>,
    ) {
        @Suppress("TooGenericExceptionCaught")
        fun parse(
            context: ParsingContext,
            parent: Any,
            externalObjectKey: String,
            externalObject: JSONObject,
        ): ExternalObject? {
            val result = try {
                if (!matcher.matches(parser, parent, externalObjectKey, externalObject)) return null
                Result.success(checkNotNull(parser.deserialize(context, externalObject)) {
                    "External object deserializer must return a non-null value"
                })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                context.logger.logError(e)
                Result.failure(e)
            }
            return ExternalObject(externalObject, result)
        }
    }
}
