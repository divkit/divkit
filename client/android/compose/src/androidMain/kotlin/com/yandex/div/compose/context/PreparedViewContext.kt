package com.yandex.div.compose.context

import com.yandex.div.evaluable.EvaluableException
import com.yandex.div.model.DivData
import com.yandex.div.model.DivVariable
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.function.LocalFunction
import com.yandex.div.runtime.function.toLocalFunctions

/** Owns the prepared work until the context is adopted on main. */
internal class PreparedViewContext(
    private val factory: DivViewContextFactory,
    private val data: DivData,
    private var create: (() -> DivViewContext)?,
) {
    private var context: DivViewContext? = null

    fun getOrCreate(owner: DivViewContextFactory, data: DivData): DivViewContext? {
        if (owner !== factory || data !== this.data) return null
        return context ?: create?.invoke()?.also {
            context = it
            create = null
        }
    }

    fun contains(context: DivViewContext): Boolean = this.context === context

    fun consume(owner: DivViewContextFactory, data: DivData): DivViewContext? =
        getOrCreate(owner, data)?.also { context = null }
}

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

internal val DivVariable.initializer: Expression<*>
    get() = when (this) {
        is DivVariable.Array -> value.value
        is DivVariable.Bool -> value.value
        is DivVariable.Color -> value.value
        is DivVariable.Dict -> value.value
        is DivVariable.Integer -> value.value
        is DivVariable.Number -> value.value
        is DivVariable.Property -> value.get
        is DivVariable.Str -> value.value
        is DivVariable.Url -> value.value
    }
