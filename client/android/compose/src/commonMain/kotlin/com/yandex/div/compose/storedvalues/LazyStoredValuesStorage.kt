package com.yandex.div.compose.storedvalues

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.di.Names
import com.yandex.div.core.json.JsonObject
import com.yandex.div.evaluable.ScopedStoredValueProvider
import com.yandex.div.runtime.storedvalue.StoredValue
import com.yandex.div.runtime.storedvalue.StoredValueException
import com.yandex.div.runtime.storedvalue.StoredValueScope
import com.yandex.div.runtime.storedvalue.StoredValuesStorage
import com.yandex.div.storage.StoredValuesRepository
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import com.yandex.div.runtime.storedvalue.StoredValuesRepository as RuntimeRepository

@DivViewScope
@OptIn(ExperimentalTime::class)
@Inject
internal class LazyStoredValuesStorage(
    @param:Named(Names.CARD_ID) private val cardId: String,
    clock: Clock,
    private val reporter: DivReporter,
    repository: Lazy<StoredValuesRepository>,
) : ScopedStoredValueProvider, DivStoredValuesStorage {

    private val storage by lazy {
        StoredValuesStorage(
            repository = object : RuntimeRepository {
                override fun get(id: String): JsonObject? = repository.value.get(id)
                override fun put(id: String, value: JsonObject) = repository.value.put(id, value)
                override fun remove(id: String) = repository.value.remove(id)
            },
            currentTimeMillis = { clock.now().toEpochMilliseconds() },
        )
    }

    override fun get(name: String, scope: String): Any? {
        return getValue(
            name = name,
            scope = StoredValueScope.fromString(scope)
        )
    }

    fun getValue(
        name: String,
        scope: StoredValueScope
    ): Any? {
        return getStoredValue(name, scope)?.getValue()
    }

    override fun getStoredValue(
        name: String,
        scope: DivStoredValueScope,
    ): StoredValue? {
        return getStoredValue(name, scope.toInternalScope())
    }

    private fun getStoredValue(
        name: String,
        scope: StoredValueScope,
    ): StoredValue? {
        try {
            return storage.getValue(
                name = name,
                scope = scope,
                cardId = cardId,
            )
        } catch (e: StoredValueException) {
            reporter.reportError(e.message)
        }
        return null
    }

    @Suppress("TooGenericExceptionCaught")
    override fun setValue(
        value: StoredValue,
        scope: DivStoredValueScope,
        lifetime: Long,
    ) {
        if (value is StoredValue.DoubleStoredValue && !value.value.isFinite()) {
            reporter.reportError("Failed to store value '${value.name}': number must be finite.")
            return
        }

        try {
            setValue(value, scope.toInternalScope(), lifetime)
        } catch (e: Exception) {
            reporter.reportError("Failed to store value '${value.name}': ${e.message}")
        }
    }

    fun setValue(
        value: StoredValue,
        scope: StoredValueScope,
        lifetime: Long,
    ) {
        storage.setValue(
            value = value,
            scope = scope,
            cardId = cardId,
            lifetime = lifetime,
        )
    }
}

private fun DivStoredValueScope.toInternalScope(): StoredValueScope {
    return when (this) {
        DivStoredValueScope.Global -> StoredValueScope.Global
        DivStoredValueScope.Card -> StoredValueScope.Card
    }
}
