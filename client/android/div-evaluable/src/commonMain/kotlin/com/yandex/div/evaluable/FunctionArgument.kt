package com.yandex.div.evaluable

public data class FunctionArgument(
    val type: EvaluableType,
    internal val isVariadic: Boolean = false
)
