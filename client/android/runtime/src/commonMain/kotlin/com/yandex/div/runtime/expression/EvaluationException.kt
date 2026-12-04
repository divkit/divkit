package com.yandex.div.runtime.expression

import com.yandex.div.core.log.Log

private const val MAX_TO_STRING_LENGTH = 100
private const val ELLIPSIS = "..."

internal class EvaluationException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

internal fun typeMismatch(
    expressionKey: String,
    rawExpression: String,
    wrongTypeValue: Any?,
    cause: Throwable? = null,
) = EvaluationException(
    "Expression '$expressionKey': '$rawExpression' received value of wrong type: '$wrongTypeValue'",
    cause,
)

internal fun invalidValue(
    expressionKey: String,
    rawExpression: String,
    wrongValue: Any?,
    cause: Throwable? = null,
) = EvaluationException(
    "Field '$expressionKey' with expression '$rawExpression' received wrong value: '$wrongValue'",
    cause,
)

internal fun invalidValue(path: String, value: Any?) =
    EvaluationException("Value '${value.trimLength()}' at path '$path' is not valid")

internal fun resolveFailed(key: String, value: Any?, cause: Throwable? = null) =
    EvaluationException("Value '${value.trimLength()}' for key '$key' could not be resolved", cause)

internal fun missingVariable(expression: String, variableName: String, cause: Throwable) =
    EvaluationException("Variable '$variableName' is missing. Expression: $expression", cause)

internal fun logEvaluationError(error: Exception) {
    if (Log.isEnabled) Log.e("ExpressionResolver", "Expression evaluation failed", error)
}

private fun Any?.trimLength(): String {
    val fullMessage = this.toString()
    return if (fullMessage.length > MAX_TO_STRING_LENGTH) {
        fullMessage.take(MAX_TO_STRING_LENGTH - ELLIPSIS.length) + ELLIPSIS
    } else {
        fullMessage
    }
}
