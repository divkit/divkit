package com.yandex.div.runtime.variable

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

internal actual val variableDispatcher: CoroutineDispatcher = Dispatchers.Unconfined
