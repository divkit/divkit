package com.yandex.div.runtime.expression

import com.yandex.div.runtime.variable.DeclarationObserver
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.runtime.variable.VariableSource

internal class ScopeTestVariables : VariableSource {
    private val variables = mutableMapOf<String, Variable>()
    val declarationObservers = mutableListOf<DeclarationObserver>()
    val requests = mutableListOf<String>()

    fun resolver(logger: EvaluationErrorLogger = EvaluationErrorLogger { }): ExpressionResolverImpl =
        ExpressionResolverImpl(ExpressionScope(this, logger = logger))

    operator fun set(name: String, value: Any?) {
        val previous = variables[name]
        when {
            value is String && previous is Variable.StringVariable -> previous.set(value)
            value is Long && previous is Variable.IntegerVariable -> previous.set(value)
            else -> {
                if (previous != null) {
                    variables.remove(name)
                    declarationObservers.toList().forEach { it.onUndeclared(previous) }
                }
                val variable = when (value) {
                    null -> return
                    is String -> Variable.StringVariable(name, value)
                    is Long -> Variable.IntegerVariable(name, value)
                    else -> error("Unsupported test value: $value")
                }
                declare(variable)
            }
        }
    }

    fun declare(variable: Variable) {
        check(variable.name !in variables)
        variables[variable.name] = variable
        declarationObservers.toList().forEach { it.onDeclared(variable) }
    }

    override fun getMutableVariable(name: String): Variable? {
        requests += name
        return variables[name]
    }

    override fun observeDeclaration(observer: DeclarationObserver) {
        declarationObservers += observer
    }

    override fun removeDeclarationObserver(observer: DeclarationObserver) {
        declarationObservers -= observer
    }

    override fun observeVariables(observer: (Variable) -> Unit) {
        variables.values.forEach { it.addObserver(observer) }
    }

    override fun removeVariablesObserver(observer: (Variable) -> Unit) {
        variables.values.forEach { it.removeObserver(observer) }
    }

    override fun receiveVariablesUpdates(observer: (Variable) -> Unit) {
        variables.values.forEach(observer)
    }
}

internal class TestExpressionConstants(
    private val values: Map<String, Any>,
) : ExpressionConstants {

    override fun get(name: String): Any? = values[name]

    override fun observe(name: String, callback: () -> Unit): AutoCloseable = NoOpCloseable
}
