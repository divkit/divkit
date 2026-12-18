package com.yandex.div.compose.expressions

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.async.PreparedExpression
import com.yandex.div.compose.async.readPreparationInput
import com.yandex.div.compose.di.DivLocalScope
import com.yandex.div.compose.variables.VariableAndConstantProvider
import com.yandex.div.evaluable.ScopedStoredValueProvider
import com.yandex.div.runtime.expression.ExpressionConstants
import com.yandex.div.runtime.expression.ExpressionResolverImpl
import com.yandex.div.runtime.expression.ExpressionScope
import com.yandex.div.runtime.function.FunctionProviderDecorator
import com.yandex.div.runtime.variable.VariableSource
import dev.zacsweers.metro.Inject

@DivLocalScope
internal class DivComposeExpressionResolver private constructor(
    private val functionProvider: FunctionProviderDecorator,
    private val reporter: DivReporter,
    private val storedValueProvider: ScopedStoredValueProvider,
    private val variableProvider: VariableAndConstantProvider,
    private val prepared: PreparedValues,
    constants: ExpressionConstants,
) : ExpressionResolverImpl(
    ExpressionScope(
        variables = variableProvider.controller.variableSource,
        constants = constants,
        storedValues = storedValueProvider::get,
        functionProvider = functionProvider,
        preparedValue = { prepared.find(it)?.value },
        logger = { reporter.reportError(it) },
        reportWarning = { _, message -> reporter.reportWarning(message) },
    )
) {
    @Inject
    constructor(
        functionProvider: FunctionProviderDecorator,
        reporter: DivReporter,
        storedValueProvider: ScopedStoredValueProvider,
        variableProvider: VariableAndConstantProvider,
    ) : this(
        functionProvider,
        reporter,
        storedValueProvider,
        variableProvider,
        PreparedValues(variableProvider),
        variableProvider.constants,
    )

    val variableSource: VariableSource get() = variableProvider.controller.variableSource

    internal val expressionPreparationInput: (String) -> Any?
        get() = variableProvider::readPreparationInput

    internal val expressionPreparationGeneration: Int get() = prepared.generation

    internal fun findPreparedExpression(rawExpression: String): PreparedExpression? =
        prepared.find(rawExpression)

    internal fun installPreparedExpressions(
        generation: Int,
        expressions: List<PreparedExpression>,
    ): Int = prepared.install(generation, expressions)

    fun withPropertyNewValueVariable(
        variableName: String,
        value: Any,
    ): DivComposeExpressionResolver = DivComposeExpressionResolver(
        functionProvider,
        reporter,
        storedValueProvider,
        variableProvider,
        PreparedValues(variableProvider),
        object : ExpressionConstants by variableProvider.constants {
            override fun get(name: String): Any? {
                return if (name == variableName) {
                    value
                } else {
                    variableProvider.constants.get(name)
                }
            }

            override fun observe(name: String, callback: () -> Unit): AutoCloseable {
                return if (name == variableName) {
                    AutoCloseable {}
                } else {
                    variableProvider.constants.observe(name, callback)
                }
            }
        },
    )

    override fun close() {
        prepared.clear()
        super.close()
    }
}

private class PreparedValues(private val provider: VariableAndConstantProvider) {
    private var values: MutableMap<String, PreparedExpression>? = null
    var generation: Int = 0
        private set

    fun find(rawExpression: String): PreparedExpression? {
        val expression = values?.get(rawExpression) ?: return null
        if (expression.matches(provider::readPreparationInput)) return expression
        values?.remove(rawExpression)
        return null
    }

    fun install(generation: Int, expressions: List<PreparedExpression>): Int {
        if (generation != this.generation) return 0
        val valid = expressions.filter { it.matches(provider::readPreparationInput) }
        if (valid.isEmpty()) return 0
        val cache = values ?: mutableMapOf<String, PreparedExpression>().also { values = it }
        valid.forEach { cache[it.rawExpression] = it }
        return valid.size
    }

    fun clear() {
        values = null
        generation++
    }
}
