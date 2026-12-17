package com.yandex.div.runtime.expression

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.evaluable.EvaluationContext
import com.yandex.div.evaluable.ScopedStoredValueProvider
import com.yandex.div.evaluable.function.GeneratedBuiltinFunctionProvider
import com.yandex.div.model.DivFunction
import com.yandex.div.runtime.function.FunctionProviderDecorator
import com.yandex.div.runtime.function.toLocalFunctions
import com.yandex.div.runtime.variable.DeclarationObserver
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.runtime.variable.VariableSource

/** Inputs supplied by the owner of a card or element scope. */
@InternalApi
public class ExpressionScope(
    internal val variables: VariableSource,
    internal val constants: ExpressionConstants? = null,
    internal val storedValues: (name: String, scope: String) -> Any? = { _, _ -> null },
    internal val functions: List<DivFunction> = emptyList(),
    internal val logger: EvaluationErrorLogger = EvaluationErrorLogger.LOG,
    internal val reportWarning: (expression: String, message: String) -> Unit = { _, _ -> },
    internal val functionProvider: FunctionProviderDecorator? = null,
    internal val preparedValue: ((String) -> Any?)? = null,
) {
    internal fun createEvaluationContext(): EvaluationContext = EvaluationContext(
        variableProvider = ::getValue,
        storedValueProvider = object : ScopedStoredValueProvider {
            override fun get(name: String, scope: String): Any? = storedValues(name, scope)
        },
        functionProvider = functionProvider
            ?: (FunctionProviderDecorator(GeneratedBuiltinFunctionProvider) + functions.toLocalFunctions()),
        warningSender = { context, message -> reportWarning(context.evaluable.rawExpr, message) },
    )

    internal fun getValue(name: String): Any? =
        constants?.get(name) ?: variables.getMutableVariable(name)?.getValue()

    internal fun observe(name: String, callback: () -> Unit): AutoCloseable {
        val constants = constants
        return if (constants?.get(name) != null) {
            constants.observe(name, callback)
        } else {
            VariableObservation(variables, name, callback).apply { start() }
        }
    }
}

/** Read-only values that shadow variables, including observable item values. */
@InternalApi
public interface ExpressionConstants {
    /** Returns the constant for [name], or `null` to use variable lookup. */
    public fun get(name: String): Any?

    /** Observes changes to a constant that is present in this scope. */
    public fun observe(name: String, callback: () -> Unit): AutoCloseable
}

private class VariableObservation(
    private val source: VariableSource,
    private val name: String,
    private val callback: () -> Unit,
) : DeclarationObserver, AutoCloseable {

    private var variable: Variable? = null
    private var closed = false
    private val observer: (Variable) -> Unit = { if (!closed && it === variable) callback() }

    @Suppress("TooGenericExceptionCaught")
    fun start() {
        try {
            source.observeDeclaration(this)
            updateVariable()
        } catch (e: Throwable) {
            runCatching { close() }.exceptionOrNull()?.takeIf { it !== e }?.let(e::addSuppressed)
            throw e
        }
    }

    override fun onDeclared(variable: Variable) = onDeclarationChanged(variable)

    override fun onUndeclared(variable: Variable) = onDeclarationChanged(variable)

    private fun onDeclarationChanged(variable: Variable) {
        if (!closed && variable.name == name && updateVariable()) callback()
    }

    private fun updateVariable(): Boolean {
        val current = source.getMutableVariable(name)
        val previous = variable
        if (current === previous || closed) return false
        variable = current
        previous?.removeObserver(observer)
        current?.addObserver(observer)
        if (closed) current?.removeObserver(observer)
        return true
    }

    override fun close() {
        if (closed) return
        closed = true
        try {
            source.removeDeclarationObserver(this)
        } finally {
            variable?.removeObserver(observer)
            variable = null
        }
    }
}
