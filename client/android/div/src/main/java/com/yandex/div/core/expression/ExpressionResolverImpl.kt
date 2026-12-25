package com.yandex.div.core.expression

import com.yandex.div.core.Disposable
import com.yandex.div.core.ObserverList
import com.yandex.div.core.expression.local.RuntimeStore
import com.yandex.div.core.expression.variables.ConstantsProvider
import com.yandex.div.core.expression.variables.VariableAndConstantController
import com.yandex.div.core.expression.variables.VariableController
import com.yandex.div.core.view2.errors.ErrorCollector
import com.yandex.div.data.Variable
import com.yandex.div.evaluable.Evaluable
import com.yandex.div.evaluable.EvaluableException
import com.yandex.div.evaluable.Evaluator
import com.yandex.div.evaluable.MissingVariableException
import com.yandex.div.internal.parser.Converter
import com.yandex.div.internal.parser.TypeHelper
import com.yandex.div.internal.parser.ValueValidator
import com.yandex.div.internal.variables.evaluableValueToFieldValue
import com.yandex.div.json.ParsingErrorLogger
import com.yandex.div.json.ParsingException
import com.yandex.div.json.ParsingExceptionReason
import com.yandex.div.json.SILENT_PARSING_EXCEPTION
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div.json.invalidValue
import com.yandex.div.json.missingVariable
import com.yandex.div.json.resolveFailed
import com.yandex.div.json.typeMismatch
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

internal class ExpressionResolverImpl(
    val runtimeStore: RuntimeStore,
    val variableController: VariableController,
    val evaluator: Evaluator,
    private val errorCollector: ErrorCollector,
    val itemBuilderData: String? = null
) : ExpressionResolver {

    private val evaluationsCache = ConcurrentHashMap<String, Any>()
    private val varToExpressions = mutableMapOf<String, MutableSet<String>>()

    private val expressionObservers = ConcurrentHashMap<String, ObserverList<() -> Unit>>()

    var suppressMissingVariableException: Boolean = false

    override fun <R, T : Any> get(
        expressionKey: String,
        rawExpression: String,
        evaluable: Evaluable,
        converter: Converter<R, T?>?,
        validator: ValueValidator<T>,
        fieldType: TypeHelper<T>,
        logger: ParsingErrorLogger
    ): T {
        return try {
            tryResolve(expressionKey, rawExpression, evaluable, converter, validator, fieldType)
        } catch (e: ParsingException) {
            if (e.reason == ParsingExceptionReason.MISSING_VARIABLE) {
                if (suppressMissingVariableException) {
                    throw SILENT_PARSING_EXCEPTION
                }
                throw e
            }
            logger.logError(e)
            errorCollector.logError(e)
            tryResolve(expressionKey, rawExpression, evaluable, converter, validator, fieldType)
        }
    }

    private fun <R : Any, T : Any> tryResolve(
        expressionKey: String,
        rawExpression: String,
        evaluable: Evaluable,
        converter: Converter<R, T?>?,
        validator: ValueValidator<T>,
        fieldType: TypeHelper<T>,
    ): T {
        val result = try {
            // Keep cached results evaluator-native. Adapt only legacy JSON model fields.
            getEvaluationResult<Any>(rawExpression, evaluable).evaluableValueToFieldValue(fieldType) as R
        } catch (e: EvaluableException) {
            val variableName = tryGetMissingVariableName(e)

            if (variableName != null) {
                throw missingVariable(rawExpression, variableName, e)
            }
            throw resolveFailed(expressionKey, rawExpression, e)
        }

        val convertedValue = if (fieldType.isTypeValid(result)) {
            result as T
        } else {
            safeConvert(expressionKey, rawExpression, converter, result, fieldType)
                ?: throw invalidValue(expressionKey, rawExpression, result)
        }

        safeValidate(expressionKey, rawExpression, validator, convertedValue)

        return convertedValue
    }

    private fun <R : Any> getEvaluationResult(
        rawExpression: String,
        evaluable: Evaluable
    ): R {
        return evaluationsCache[rawExpression]?.let {
            it as R
        } ?: run {
            val evalResult = evaluator.eval<R>(evaluable)
            if (evaluable.checkIsCacheable()) {
                registerExpression(rawExpression, evaluable.variables, evalResult)
            }
            evalResult
        }
    }

    private fun tryGetMissingVariableName(e: EvaluableException): String? {
        if (e is MissingVariableException) {
            return e.variableName
        }

        return null
    }

    private fun <R, T> safeConvert(
        expressionKey: String,
        rawExpression: String,
        converter: Converter<R, T?>?,
        rawValue: R,
        fieldType: TypeHelper<T>
    ): T? {
        val convertedValue = if (converter == null) {
            // cast is unsafe but we hope that safeValidate() will check this type later
            rawValue as? T
        } else {
            try {
                // We need to guard with try..catch because at this point we're
                // not sure that resolved expression type is same type that converter accepts.
                converter.invoke(rawValue)
            } catch (e: ClassCastException) {
                throw typeMismatch(
                    expressionKey = expressionKey,
                    rawExpression = rawExpression,
                    wrongTypeValue = rawValue,
                    cause = e,
                )
            } catch (e: Exception) {
                // okay to catch exceptions here cause convertors may
                // throw different types of errors from common ClassCastException
                // up to specific NumberFormatException.
                throw invalidValue(
                    expressionKey = expressionKey,
                    rawExpression = rawExpression,
                    wrongValue = rawValue,
                    cause = e,
                )
            }
        }

        fun fieldAwaitsStringButValueNotConverted(value: T?): Boolean {
            if (value == null) {
                return false
            }
            return fieldType.typeDefault is String && !fieldType.isTypeValid(value)
        }

        return if (fieldAwaitsStringButValueNotConverted(convertedValue)) {
            convertedValue.toString() as T
        } else {
            convertedValue
        }
    }

    private fun <T> safeValidate(
        expressionKey: String,
        rawExpression: String,
        validator: ValueValidator<T>,
        convertedValue: T
    ) {
        try {
            // We need to guard with try..catch because at this point we're
            // not sure that resolved expression type is same type that validator checks.
            if (!validator.isValid(convertedValue)) {
                throw invalidValue(rawExpression, convertedValue)
            }
        } catch (e: ClassCastException) {
            throw typeMismatch(
                expressionKey = expressionKey,
                rawExpression = rawExpression,
                wrongTypeValue = convertedValue,
                cause = e,
            )
        }
    }

    override fun notifyResolveFailed(e: ParsingException) {
        errorCollector.logError(e)
    }

    private fun registerExpression(rawExpression: String, variableNames: List<String>, result: Any? = null) {
        synchronized(varToExpressions) {
            variableNames.forEach { name ->
                varToExpressions.getOrPut(name) { mutableSetOf() }.add(rawExpression)
            }
            if (result != null) evaluationsCache[rawExpression] = result
        }
    }

    override fun subscribeToExpression(
        rawExpression: String,
        variableNames: List<String>,
        callback: () -> Unit
    ): Disposable {
        registerExpression(rawExpression, variableNames)
        val observers = expressionObservers.getOrPut(rawExpression) { ObserverList() }
        synchronized(observers) { observers.addObserver(callback) }
        return Disposable { synchronized(observers) { observers.removeObserver(callback) } }
    }

    override fun getVariable(name: String): Variable? {
        return variableController.getMutableVariable(name)
    }

    internal fun subscribeOnVariables() {
        variableController.setOnAnyVariableChangeCallback(owner = this) { v ->
            val capturedExpressions = synchronized(varToExpressions) {
                varToExpressions[v.name]?.toList()?.onEach { evaluationsCache.remove(it) }
            }
            capturedExpressions?.forEach { expr ->
                expressionObservers[expr]?.notifyObservers()
            }
        }
    }

    internal fun ObserverList<() -> Unit>.notifyObservers() {
        val iterator = synchronized(this) { iterator() }

        fun nextObserver() = synchronized(this) {
            if (iterator.hasNext()) iterator.next() else null
        }

        var callback = nextObserver()
        try {
            while (callback != null) {
                callback()
                callback = nextObserver()
            }
        } finally {
            // Only drain an interrupted iteration. An exhausted iterator may already have compacted the list.
            if (callback != null) {
                synchronized(this) { iterator.forEach { } }
            }
        }
    }

    internal fun restoreSubscriptions() = variableController.restoreSubscriptions()

    internal fun withConstants(pathSegment: String,
                               constants: ConstantsProvider): ExpressionResolverImpl {
        val variableAndConstantController = VariableAndConstantController(variableController, constants)
        return ExpressionResolverImpl(
            runtimeStore = this.runtimeStore,
            variableController = variableAndConstantController,
            evaluator = Evaluator(
                evaluationContext = evaluator.evaluationContext.copy(
                    variableProvider = variableAndConstantController,
                )
            ),
            errorCollector = errorCollector,
            itemBuilderData = pathSegment,
        )
    }

    fun validateItemBuilderDataElement(element: Any, index: Int): JSONObject? {
        return element as? JSONObject ?: run {
            errorCollector.logError(typeMismatch(index, element))
            null
        }
    }
}
