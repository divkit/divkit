package com.yandex.div.model.expression

import com.yandex.div.core.annotations.InternalApi

/**
 * Represents a string literal with expression-language escapes. Evaluation processes
 * the escapes in [value], so `\@{name}` yields the literal text `@{name}`.
 * [rawValue] contains the original text with its escapes.
 *
 * @property defaultValue The string returned when escape processing fails.
 */
@InternalApi
public class StringConstantExpression(
    public val value: String,
    public val defaultValue: String = "",
) : Expression<String>() {

    /** The result of processing [value], shared by resolvers using this instance. */
    public var cachedValue: String? = null

    override val rawValue: Any
        get() = value
}
