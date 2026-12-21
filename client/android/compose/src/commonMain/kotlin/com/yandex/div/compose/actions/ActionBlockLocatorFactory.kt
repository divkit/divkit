package com.yandex.div.compose.actions

import com.yandex.div.model.DivBase
import com.yandex.div.runtime.action.DivBlockLocator

/**
 * Creates a fresh locator using the card state at the time of the lookup.
 */
internal fun interface ActionBlockLocatorFactory {
    fun create(
        useRenderedStates: Boolean,
        actionOwner: DivBase?,
        actionNamespace: String?,
    ): DivBlockLocator
}
