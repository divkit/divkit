package com.yandex.div.evaluable

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.evaluable.function.GeneratedBuiltinFunctionProvider

/** The built-in functions and methods available in DivKit expressions. */
public val builtinFunctionProvider: FunctionProvider
    get() = GeneratedBuiltinFunctionProvider

@InternalApi
public fun warmUpBuiltinFunctionProvider() {
    GeneratedBuiltinFunctionProvider.warmUp()
}
