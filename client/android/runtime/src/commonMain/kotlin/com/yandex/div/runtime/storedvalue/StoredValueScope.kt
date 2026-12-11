package com.yandex.div.runtime.storedvalue

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.DivActionSetStoredValue

@InternalApi
public enum class StoredValueScope {
    Global,
    Card;

    public companion object {

        public fun fromString(value: String?): StoredValueScope {
            return when (value) {
                "card" -> Card
                else -> Global
            }
        }
    }
}

@InternalApi
public fun DivActionSetStoredValue.Scope?.toStoredValueScope(): StoredValueScope {
    return when (this) {
        DivActionSetStoredValue.Scope.CARD -> StoredValueScope.Card
        DivActionSetStoredValue.Scope.GLOBAL, null -> StoredValueScope.Global
    }
}
