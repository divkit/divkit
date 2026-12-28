package com.yandex.div.compose.introspection

import com.yandex.div.core.introspection.ValueProvider
import com.yandex.div.core.introspection.ValueType

internal class RecordingValueProvider : ValueProvider {
    private val values = mutableMapOf<List<String>, Any?>()
    private val observers = mutableMapOf<() -> Unit, List<String>>()
    var reads = 0
        private set

    operator fun set(vararg keys: String, value: Any?) {
        val path = keys.toList()
        values[path] = value
        observers.filterValues { it == path }.keys.forEach { it() }
    }

    @Suppress("UNCHECKED_CAST")
    override fun <T : Any> get(type: ValueType<T>, vararg keys: String): Result<T?> {
        reads++
        return Result.success(values[keys.toList()] as T?)
    }

    override fun <T : Any> observe(
        type: ValueType<T>,
        vararg keys: String,
        onChanged: (Result<T?>) -> Unit,
    ): AutoCloseable {
        val notify = { onChanged(get(type, *keys)) }
        observers[notify] = keys.toList()
        notify()
        return AutoCloseable { observers.remove(notify) }
    }
}
