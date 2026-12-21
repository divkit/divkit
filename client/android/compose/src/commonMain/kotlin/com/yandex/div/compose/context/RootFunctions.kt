package com.yandex.div.compose.context

import com.yandex.div.evaluable.EvaluableException
import com.yandex.div.model.DivData
import com.yandex.div.runtime.function.LocalFunction
import com.yandex.div.runtime.function.toLocalFunctions

internal class RootFunctions private constructor(
    private val functions: List<LocalFunction>?,
) {
    fun get(data: DivData): List<LocalFunction> = functions ?: data.functions.orEmpty().toLocalFunctions()

    companion object {
        val OnDemand = RootFunctions(null)

        fun prepare(data: DivData): RootFunctions = try {
            RootFunctions(data.functions.orEmpty().toLocalFunctions())
        } catch (_: EvaluableException) {
            OnDemand
        }
    }
}
