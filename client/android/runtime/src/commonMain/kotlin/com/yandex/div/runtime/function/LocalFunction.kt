package com.yandex.div.runtime.function

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.evaluable.Evaluable
import com.yandex.div.evaluable.EvaluableType
import com.yandex.div.evaluable.EvaluationContext
import com.yandex.div.evaluable.Evaluator
import com.yandex.div.evaluable.ExpressionContext
import com.yandex.div.evaluable.Function
import com.yandex.div.evaluable.FunctionArgument
import com.yandex.div.runtime.expression.withModelValues

/**
 * Function declared in a card, its arguments are available in the body as variables.
 */
@InternalApi
public class LocalFunction(
    override val name: String,
    override val declaredArgs: List<FunctionArgument>,
    override val resultType: EvaluableType,
    private val argNames: List<String>,
    body: String,
) : Function() {

    override val isPure: Boolean = false

    private val evaluable = Evaluable.lazy(body)

    override fun evaluate(
        evaluationContext: EvaluationContext,
        expressionContext: ExpressionContext,
        args: List<Any>,
    ): Any {
        val argsMap = mutableMapOf<String, Any>()
        argNames.forEachIndexed { index, name ->
            argsMap[name] = args[index]
        }
        val newContext = evaluationContext.copy(variableProvider = argsMap::get)
        return Evaluator(newContext.withModelValues()).eval(evaluable)
    }
}
