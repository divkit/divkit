package com.yandex.div.compose.variables

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.model.DivEvaluableType
import com.yandex.div.parser.json.missingVariable
import com.yandex.div.runtime.variable.DeclarationObserver
import com.yandex.div.runtime.variable.Variable

@Composable
internal fun mutableStateFromVariable(
    variableName: String,
    defaultValue: String
): MutableState<String> {
    return mutableStateFromStringVariable(variableName)
        ?: remember { mutableStateOf(defaultValue) }
}

@Composable
internal fun mutableStateFromVariable(
    variableName: String,
    defaultValue: Boolean
): MutableState<Boolean> {
    return mutableStateFromBooleanVariable(variableName)
        ?: remember { mutableStateOf(defaultValue) }
}

@Composable
internal fun mutableStateFromVariable(
    variableName: String,
    defaultValue: Long
): MutableState<Long> {
    return mutableStateFromIntegerVariable(variableName)
        ?: remember { mutableLongStateOf(defaultValue) }
}

@Composable
internal fun mutableStateFromStringVariable(variableName: String): MutableState<String>? {
    return rememberVariableMutableState(
        variableName = variableName,
        readValue = { it.getValue().toString() },
        validate = { variable ->
            if (variable.isStringVariable) {
                null
            } else {
                "variable [$variableName] is not a string variable"
            }
        },
    )
}

@Composable
internal fun mutableStateFromBooleanVariable(variableName: String): MutableState<Boolean>? {
    return rememberVariableMutableState(
        variableName = variableName,
        readValue = { it.getValue() as Boolean },
        validate = { variable ->
            if (variable is Variable.BooleanVariable ||
                variable.isProperty(DivEvaluableType.BOOLEAN)
            ) {
                null
            } else {
                "variable [$variableName] is not a boolean variable"
            }
        },
    )
}

@Composable
internal fun mutableStateFromIntegerVariable(variableName: String): MutableState<Long>? {
    return rememberVariableMutableState(
        variableName = variableName,
        readValue = { it.getValue() as Long },
        validate = { variable ->
            if (variable is Variable.IntegerVariable ||
                variable.isProperty(DivEvaluableType.INTEGER)
            ) {
                null
            } else {
                "variable [$variableName] is not an integer variable"
            }
        },
    )
}

@Composable
private fun <T : Any> rememberVariableMutableState(
    variableName: String,
    readValue: (Variable) -> T,
    validate: (Variable) -> String?,
): MutableState<T>? {
    val localComponent = LocalComponent.current
    val variableProvider = localComponent.variableProvider
    val reporter = localComponent.reporter
    var declarationCount by remember(variableName, variableProvider) { mutableIntStateOf(0) }
    val declaredVariable = remember(variableName, variableProvider, declarationCount) {
        variableProvider.getVariable(variableName).also {
            if (it == null) reporter.reportError(missingVariable(variableName))
        }
    }

    ObserveDeclaration(variableName, variableProvider, declaredVariable) { declarationCount++ }
    if (declaredVariable == null) return null

    val variable = remember(declaredVariable) {
        val error = validate(declaredVariable)
        if (error != null) {
            reporter.reportError(error)
            null
        } else {
            declaredVariable
        }
    } ?: return null

    return remember(variable) {
        DivVariableMutableState(
            variable = variable,
            readValue = readValue,
            writeValue = { variable, value ->
                try {
                    variable.setValueDirectly(value)
                } catch (e: Exception) {
                    reporter.reportError(e)
                }
            },
        )
    }
}

@Composable
private fun ObserveDeclaration(
    variableName: String,
    variableProvider: VariableAndConstantProvider,
    declaredVariable: Variable?,
    onDeclared: () -> Unit,
) {
    DisposableEffect(variableName, variableProvider) {
        val variableSource = variableProvider.controller.variableSource
        val observer = object : DeclarationObserver {
            override fun onDeclared(variable: Variable) {
                if (variable.name == variableName) onDeclared()
            }

            override fun onUndeclared(variable: Variable) = Unit
        }
        variableSource.observeDeclaration(observer)
        // The variable may have been declared after the lookup and before the observer.
        if (variableProvider.getVariable(variableName) !== declaredVariable) onDeclared()
        onDispose {
            variableSource.removeDeclarationObserver(observer)
        }
    }
}

private class DivVariableMutableState<T : Any>(
    private val variable: Variable,
    private val readValue: (Variable) -> T,
    private val writeValue: (Variable, T) -> Unit,
) : MutableState<T>, RememberObserver {
    private val observer = ::onVariableChanged

    private var _value by mutableStateOf(readValue(variable))

    override var value: T
        get() = _value
        set(newValue) {
            writeValue(variable, newValue)
            _value = readValue(variable)
        }

    override fun component1(): T = value
    override fun component2(): (T) -> Unit = { value = it }

    override fun onRemembered() {
        variable.addObserver(observer)
    }

    override fun onForgotten() {
        variable.removeObserver(observer)
    }

    override fun onAbandoned() = Unit

    private fun onVariableChanged(variable: Variable) {
        _value = readValue(variable)
    }
}

internal val Variable.isStringVariable: Boolean
    get() = this is Variable.StringVariable || isProperty(DivEvaluableType.STRING)

private fun Variable.isProperty(type: DivEvaluableType): Boolean {
    return this is Variable.PropertyVariable && valueType == type
}
