package com.yandex.div.core.introspection

import com.yandex.div.core.annotations.ExperimentalApi

@ExperimentalApi
public interface ValueProvider : ValueReader {
    /**
     * Delivers the current result immediately and reports subsequent changes until closed.
     * An evaluation failure does not end the subscription. Closing it repeatedly is safe.
     *
     * Subscribe and close the subscription on the card's thread. Closing the scope stops
     * active subscriptions. Subscribing after that delivers one failure to [onChanged].
     */
    public fun <T : Any> observe(
        type: ValueType<T>,
        vararg keys: String,
        onChanged: (Result<T?>) -> Unit,
    ): AutoCloseable
}
