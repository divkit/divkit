package com.yandex.div.compose.introspection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.introspection.ValueProvider
import com.yandex.div.core.introspection.ValueType
import com.yandex.div.core.type.DateTime

/**
 * Returns the current result and observes changes while this call is in the composition.
 * A different provider instance starts a new subscription even if the providers compare equal.
 */
@ExperimentalApi
@Composable
public fun <T : Any> ValueProvider.observedValue(
    type: ValueType<T>,
    vararg keys: String,
): Result<T?> {
    val observation = remember(ProviderIdentity(this), type, keys.toList()) {
        ValueObservation(this, type, keys)
    }
    return observation.value
}

private class ProviderIdentity(private val provider: ValueProvider) {
    override fun equals(other: Any?): Boolean =
        other is ProviderIdentity && provider === other.provider

    override fun hashCode(): Int = provider.hashCode()
}

private class ValueObservation<T : Any>(
    provider: ValueProvider,
    type: ValueType<T>,
    keys: Array<out String>,
) : RememberObserver {
    private val state = mutableStateOf<Result<T?>?>(null, ValuePolicy())
    private val subscription = provider.observe(type, *keys) { state.value = it }

    val value: Result<T?>
        get() = checkNotNull(state.value) { "Expected a synchronous initial result" }

    override fun onRemembered() = Unit

    override fun onForgotten() = subscription.close()

    override fun onAbandoned() = subscription.close()
}

private class ValuePolicy<T : Any> : SnapshotMutationPolicy<Result<T?>?> {
    // DateTime equality ignores the time zone, which affects the displayed time.
    override fun equivalent(a: Result<T?>?, b: Result<T?>?): Boolean =
        a == b && a.timeZoneId() == b.timeZoneId()

    private fun Result<T?>?.timeZoneId() = (this?.getOrNull() as? DateTime)?.timeZone?.id
}
