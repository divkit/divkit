package com.yandex.div.core.introspection

import com.yandex.div.core.annotations.ExperimentalApi

@ExperimentalApi
public interface ValueReader {
    /**
     * Reads the value at [keys] on the card's thread. An empty path selects the root.
     * Only the final field is evaluated. Nested objects and arrays keep their expressions.
     *
     * After JSON decoding, string literals follow DivKit escaping rules. For example,
     * `\@{name}` yields the literal `@{name}`, and an unsupported escape such as `\d` fails.
     *
     * A missing or null value succeeds with null. Invalid paths, incompatible types and
     * evaluation errors fail the result. Once the scope is closed, all reads fail,
     * including reads of constants.
     */
    public fun <T : Any> get(
        type: ValueType<T>,
        vararg keys: String,
    ): Result<T?>
}
