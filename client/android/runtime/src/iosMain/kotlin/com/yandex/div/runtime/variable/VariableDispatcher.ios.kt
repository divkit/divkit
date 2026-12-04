package com.yandex.div.runtime.variable

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

internal actual val variableDispatcher: CoroutineDispatcher
    get() = Dispatchers.Main.immediate
