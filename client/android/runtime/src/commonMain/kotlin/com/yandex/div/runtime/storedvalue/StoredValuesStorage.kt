package com.yandex.div.runtime.storedvalue

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.util.currentTimeMillis

private const val CARD_PREFIX = "card_"
private const val MILLIS_IN_SECOND = 1000L

@InternalApi
public class StoredValuesStorage(
    private val repository: StoredValuesRepository,
    private val currentTimeMillis: () -> Long = ::currentTimeMillis,
) {

    @Throws(StoredValueException::class)
    public fun getValue(
        name: String,
        scope: StoredValueScope,
        cardId: String,
    ): StoredValue? {
        val id = formatId(name = name, scope = scope, cardId = cardId)
        val jsonValue = repository.get(id) ?: return null
        return try {
            if (isExpired(jsonValue) || isExpiredLegacy(jsonValue)) {
                repository.remove(id)
                null
            } else {
                StoredValueJsonParser.readValue(jsonValue, name)
            }
        } catch (e: NoSuchElementException) {
            loadFailed(name, e)
        } catch (e: ClassCastException) {
            loadFailed(name, e)
        }
    }

    public fun setValue(
        value: StoredValue,
        lifetime: Long,
        scope: StoredValueScope,
        cardId: String,
    ) {
        repository.put(
            id = formatId(name = value.name, scope = scope, cardId = cardId),
            value = StoredValueJsonParser.writeValue(
                value = value,
                lifetime = StoredValueLifetime(currentTimeMillis() / MILLIS_IN_SECOND, lifetime),
            ),
        )
    }

    private fun isExpiredLegacy(value: JsonObject): Boolean {
        val expirationTime = StoredValueJsonParser.readExpirationTime(value) ?: return false
        return currentTimeMillis() >= expirationTime
    }

    private fun isExpired(value: JsonObject): Boolean {
        val lifetime = StoredValueJsonParser.readLifetime(value) ?: return false
        val currentTimeSeconds = currentTimeMillis() / MILLIS_IN_SECOND
        return currentTimeSeconds - lifetime.timestampSeconds >= lifetime.lifetimeSeconds
    }

    private fun loadFailed(name: String, cause: Exception): Nothing {
        throw StoredValueException("Failed to load stored value: $name. ${cause.message}", cause)
    }
}

@InternalApi
public fun isStoredValueForCard(storedValueId: String, cardId: String): Boolean {
    return when {
        cardId.isEmpty() -> !storedValueId.startsWith(CARD_PREFIX)
        else -> storedValueId.startsWith(formatCardPrefix(cardId))
    }
}

private fun formatId(
    name: String,
    scope: StoredValueScope,
    cardId: String,
): String {
    val valueId = "stored_value_$name"
    return when (scope) {
        StoredValueScope.Global -> valueId
        StoredValueScope.Card -> "${formatCardPrefix(cardId)}$valueId"
    }
}

private fun formatCardPrefix(cardId: String): String = "$CARD_PREFIX${cardId}_"
