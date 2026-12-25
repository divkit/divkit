package com.yandex.div.compose.introspection

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.introspection.ValueProvider
import com.yandex.div.core.introspection.ValueType
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/**
 * Emits the current result and subsequent changes. If the collector falls behind,
 * only the latest pending result is retained. Collect on the card's thread so the
 * subscription is created and closed on that thread.
 */
@ExperimentalApi
public fun <T : Any> ValueProvider.asFlow(
    type: ValueType<T>,
    vararg keys: String,
): Flow<Result<T?>> {
    return flow {
        val updates = Channel<Result<T?>>(Channel.CONFLATED)
        val subscription = observe(type, *keys) { result ->
            updates.trySend(result)
        }
        subscription.use { emitAll(updates) }
    }
}
