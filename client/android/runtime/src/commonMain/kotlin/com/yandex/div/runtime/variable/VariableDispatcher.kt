package com.yandex.div.runtime.variable

import kotlinx.coroutines.CoroutineDispatcher
import kotlin.coroutines.EmptyCoroutineContext

internal expect val variableDispatcher: CoroutineDispatcher

internal fun runOnVariableThread(block: () -> Unit) {
    val dispatcher = variableDispatcher
    if (dispatcher.isDispatchNeeded(EmptyCoroutineContext)) {
        dispatcher.dispatch(EmptyCoroutineContext) { block() }
    } else {
        block()
    }
}
