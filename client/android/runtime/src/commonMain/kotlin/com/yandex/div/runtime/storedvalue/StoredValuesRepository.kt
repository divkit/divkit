package com.yandex.div.runtime.storedvalue

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonObject

/**
 * Persistent storage of stored value records by id.
 */
@InternalApi
public interface StoredValuesRepository {
    public fun get(id: String): JsonObject?

    public fun put(id: String, value: JsonObject)

    public fun remove(id: String)
}

@InternalApi
public class StoredValueException(
    override val message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
