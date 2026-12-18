package com.yandex.div.compose.async

import com.yandex.div.compose.variables.VariableAndConstantProvider
import com.yandex.div.core.type.Color
import com.yandex.div.evaluable.Evaluable
import com.yandex.div.evaluable.EvaluableType
import com.yandex.div.evaluable.EvaluationContext
import com.yandex.div.evaluable.Evaluator
import com.yandex.div.evaluable.Function
import com.yandex.div.evaluable.FunctionProvider
import com.yandex.div.evaluable.ScopedStoredValueProvider
import com.yandex.div.evaluable.VariableProvider
import com.yandex.div.evaluable.WarningSender
import com.yandex.div.evaluable.function.GeneratedBuiltinFunctionProvider
import com.yandex.div.runtime.variable.Variable
import kotlinx.coroutines.CancellationException

internal class PreparedExpressionPlan private constructor(
    val rawExpression: String,
    private val evaluable: Evaluable,
    val variableNames: List<String>,
) {
    fun snapshot(readInput: (String) -> Any?): Map<String, Any>? {
        val inputs = mutableMapOf<String, Any>()
        for (name in variableNames) {
            inputs[name] = readInput(name) ?: return null
        }
        return inputs
    }

    fun evaluate(
        variables: Map<String, Any>,
        functions: FunctionProvider = GeneratedBuiltinFunctionProvider,
    ): PreparedExpression? = try {
        val pureFunctions = PureFunctions(functions)
        val context = EvaluationContext(
            variableProvider = VariableProvider(variables::get),
            storedValueProvider = object : ScopedStoredValueProvider {
                override fun get(name: String, scope: String): Any? = pureFunctions.reject()
            },
            functionProvider = pureFunctions,
            warningSender = WarningSender { _, _ -> pureFunctions.reject() },
        )
        val value = Evaluator(context).eval<Any>(evaluable)
        if (!pureFunctions.rejected && evaluable.checkIsCacheable() && value.isPreparationScalar()) {
            PreparedExpression(rawExpression, value, variables.toMap())
        } else {
            null
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // The regular main-thread evaluation retains its existing errors and fallback behavior.
        null
    }

    companion object {
        fun create(rawExpression: String): PreparedExpressionPlan? = try {
            val evaluable = Evaluable.prepare(rawExpression)
            if (evaluable.dynamicVariables.isEmpty()) {
                PreparedExpressionPlan(rawExpression, evaluable, evaluable.variables.distinct())
            } else {
                null
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
}

internal class PreparedExpression(
    val rawExpression: String,
    val value: Any,
    private val variables: Map<String, Any>,
) {
    val variableNames: Set<String> get() = variables.keys

    fun matches(readScalar: (String) -> Any?): Boolean = variables.all { (name, value) ->
        readScalar(name) == value
    }
}

internal fun VariableAndConstantProvider.readPreparationInput(name: String): Any? {
    if (!isConstant(name) && getVariable(name) is Variable.PropertyVariable) {
        return null
    }
    return get(name)?.takeIf { it.isPreparationScalar() }
}

private fun Any.isPreparationScalar(): Boolean = when (this) {
    is String, is Long, is Boolean, is Color -> true
    is Double -> isFinite()
    else -> false
}

private class PureFunctions(private val delegate: FunctionProvider) : FunctionProvider {
    var rejected = false
        private set

    override fun get(name: String, args: List<EvaluableType>): Function =
        delegate.get(name, args).takeIf { it.canPrepare() } ?: reject()

    override fun getMethod(name: String, args: List<EvaluableType>): Function =
        delegate.getMethod(name, args).takeIf { it.canPrepare() } ?: reject()

    // Date operations and implicit decimal formatting can read system settings.
    private fun Function.canPrepare(): Boolean =
        isPure && resultType != EvaluableType.DATETIME &&
            declaredArgs.none { it.type == EvaluableType.DATETIME } &&
            (name != "decimalFormat" || declaredArgs.size != 2)

    fun reject(): Nothing {
        rejected = true
        throw UnsupportedPreparation()
    }
}

private class UnsupportedPreparation : RuntimeException()
