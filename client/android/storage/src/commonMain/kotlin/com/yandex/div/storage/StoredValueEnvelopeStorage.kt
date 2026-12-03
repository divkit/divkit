package com.yandex.div.storage

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonObject

/**
 * Applies the stored-value key format and expiration policy to JSON envelopes.
 *
 * A null card ID selects global scope. Access must be serialized as for [repository].
 */
@InternalApi
public class StoredValueEnvelopeStorage(
    private val repository: StoredValuesRepository,
    private val currentTimeMillis: () -> Long,
) {
    public fun get(name: String, cardId: String?): JsonObject? =
        get(name, cardId, adaptEnvelope = { it }, readLong = JsonObject::getLong)

    /**
     * Adapts the envelope once and uses the caller's [readLong] for numeric coercion and errors.
     */
    public fun <T : Any> get(
        name: String,
        cardId: String?,
        adaptEnvelope: (JsonObject) -> T,
        readLong: (T, String) -> Long,
    ): T? {
        val id = formatId(name, cardId)
        val envelope = repository.get(id) ?: return null
        val adapted = adaptEnvelope(envelope)

        if (isExpired(envelope) { readLong(adapted, it) }) {
            repository.remove(id)
            return null
        }
        return adapted
    }

    public fun put(name: String, cardId: String?, lifetime: Long, envelope: JsonObject) {
        val timestamp = currentTimeMillis() / MILLIS_PER_SECOND
        repository.put(formatId(name, cardId), envelope.modify {
            put(KEY_TIMESTAMP, timestamp)
            put(KEY_LIFETIME, lifetime)
        })
    }

    private inline fun isExpired(envelope: JsonObject, readLong: (String) -> Long): Boolean {
        if (envelope.has(KEY_TIMESTAMP) && envelope.has(KEY_LIFETIME)) {
            val timestamp = readLong(KEY_TIMESTAMP)
            val lifetime = readLong(KEY_LIFETIME)
            if (currentTimeMillis() / MILLIS_PER_SECOND - timestamp >= lifetime) return true
        }
        return if (envelope.has(KEY_EXPIRATION_TIME)) {
            val expirationTime = readLong(KEY_EXPIRATION_TIME)
            currentTimeMillis() >= expirationTime
        } else {
            false
        }
    }
}

@InternalApi
public fun isStoredValueForCard(storedValueId: String, cardId: String): Boolean {
    return when {
        cardId.isEmpty() -> !storedValueId.startsWith(CARD_PREFIX)
        else -> storedValueId.startsWith(formatCardPrefix(cardId))
    }
}

private const val KEY_TIMESTAMP = "timestamp"
private const val KEY_LIFETIME = "lifetime"
private const val KEY_EXPIRATION_TIME = "expiration_time"
private const val CARD_PREFIX = "card_"
private const val MILLIS_PER_SECOND = 1000L

private fun formatId(name: String, cardId: String?): String {
    val valueId = "stored_value_$name"
    return if (cardId == null) valueId else "${formatCardPrefix(cardId)}$valueId"
}

private fun formatCardPrefix(cardId: String): String = "$CARD_PREFIX${cardId}_"
