package com.yandex.div.runtime.variable

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlin.reflect.KClass

/**
 * Allows to introduce new variables and update existing.
 *
 * On Android and iOS, mutations run immediately on the main thread or are posted to it.
 * On JVM, mutations run inline. Call them from the thread that owns the variable observers.
 */
@Suppress("TooManyFunctions")
public class DivVariableController(
    private val internalVariableController: DivVariableController? = null,
) {
    private val lock = SynchronizedObject()
    private val variables = mutableMapOf<String, Variable>()
    private val declarationObservers = mutableListOf<DeclarationObserver>()
    private val undeclaredVariables = mutableMapOf<String, KClass<out Variable>>()
    private val declaredVariableNames = mutableSetOf<String>()
    private val pendingDeclarations = mutableMapOf<String, Any>()
    private val externalVariableRequestObservers = mutableListOf<VariableRequestObserver>()

    private val requestsObserver: VariableRequestObserver = { variableName ->
        synchronized(lock) {
            externalVariableRequestObservers.toList()
        }.forEach { it.invoke(variableName) }
    }

    public val variableSource: VariableSource = MultiVariableSource(this, requestsObserver)

    /**
     * Will declare new variable in the current instance of VariableController.
     * @throws VariableDeclarationException if a name is repeated or already declared.
     * @throws VariableMutationException if a name was previously declared with a different type.
     */
    @Suppress("TooGenericExceptionCaught")
    @Throws(VariableDeclarationException::class, VariableMutationException::class)
    public fun declare(vararg variables: Variable) {
        val declaration = Any()
        synchronized(lock) {
            val names = mutableSetOf<String>()
            val alreadyDeclaredVariables = variables.filter {
                !names.add(it.name) || it.name in declaredVariableNames || it.name in pendingDeclarations
            }

            if (alreadyDeclaredVariables.isNotEmpty()) {
                throw VariableDeclarationException(
                    """
                        Wanted to declare new variable(s) '$alreadyDeclaredVariables',
                        but variable(s) with such name(s) already exists!
                    """.trimIndent()
                )
            }

            validateVariableTypes(variables)
            names.forEach { name ->
                pendingDeclarations[name] = declaration
            }
        }

        try {
            runOnVariableThread {
                putOrUpdateInternal(variables, declaration)
            }
        } catch (e: Throwable) {
            synchronized(lock) {
                releaseDeclaration(variables, declaration)
            }
            throw e
        }
    }

    /**
     * Return variable if declared. If this variable is not found in current controller method
     * will check internal variable controllers recursively.
     *
     * Please note that changing value of given variable will change the value of global variable,
     * but not vise-versa.
     */
    public fun get(variableName: String): Variable? {
        synchronized(lock) {
            if (declaredVariableNames.contains(variableName)) {
                return variables[variableName]
            }
        }
        return internalVariableController?.get(variableName)
    }

    /**
     * Return true if variable already declared in this or internal VariableController.
     */
    public fun isDeclared(variableName: String): Boolean {
        val declared = synchronized(lock) {
            declaredVariableNames.contains(variableName)
        }
        return declared || internalVariableController?.isDeclared(variableName) == true
    }

    /**
     * Will add new global variables if they did not exist or
     * update values of existing variables.
     *
     * PLEASE NOTE THAT CHANGING VALUE OF GIVEN VARIABLES WILL
     * CHANGE VALUE OF ORIGINAL GLOBAL VARIABLES, BUT NOT VISE-VERSA!
     */
    @Throws(VariableMutationException::class)
    public fun putOrUpdate(vararg variables: Variable) {
        runOnVariableThread {
            putOrUpdateInternal(variables)
        }
    }

    /**
     * Fully replace all the variables.
     * Declare new variables, updates old values, and removes old variables which
     * are not provided in the @param variables.
     * Doesn't effect internalVariableController.
     *
     * PLEASE NOTE THAT CHANGING VALUE OF GIVEN VARIABLES WILL
     * CHANGE VALUE OF ORIGINAL GLOBAL VARIABLES, BUT NOT VISE-VERSA!
     */
    @Throws(VariableMutationException::class)
    public fun replaceAll(vararg variables: Variable) {
        runOnVariableThread {
            replaceAllInternal(*variables)
        }
    }

    /**
     * Removes all variables provided in @param variables.
     * Doesn't effect internalVariableController.
     */
    public fun removeAll(vararg variablesNames: String) {
        runOnVariableThread {
            removeVariableInternal(*variablesNames)
        }
    }

    private fun putOrUpdateInternal(variables: Array<out Variable>, declaration: Any? = null) {
        val newDeclaredVariables = mutableListOf<Variable>()
        synchronized(lock) {
            try {
                validateVariableTypes(variables)
                variables.forEach { variable ->
                    if (declaredVariableNames.add(variable.name)) {
                        newDeclaredVariables.add(variable)
                    }
                    storeVariable(variable)
                }
            } finally {
                if (declaration != null) releaseDeclaration(variables, declaration)
            }
        }
        // Declaration notifications must happen apart from updates and declarations
        // to evade errors during updates of properties which use multiple variables.
        // Property update may fail cause only part of variables just got declared.
        if (newDeclaredVariables.isNotEmpty()) {
            snapshot(declarationObservers).forEach { observer ->
                newDeclaredVariables.forEach { variable -> observer.onDeclared(variable) }
            }
        }
    }

    private fun storeVariable(variable: Variable) {
        val existing = variables[variable.name]
        if (existing === variable) return
        if (existing != null) {
            existing.setValue(from = variable)
            // TODO(DIVKIT-7313): check out thread safety
            variable.addObserver { existing.setValue(from = it) }
        } else {
            variables[variable.name] = variable
            undeclaredVariables.remove(variable.name)
        }
    }

    private fun validateVariableTypes(variables: Array<out Variable>) {
        val typesByName = mutableMapOf<String, KClass<out Variable>>()
        variables.forEach { variable ->
            val type = variable::class
            val expectedType = typesByName.getOrPut(variable.name) {
                this.variables[variable.name]?.let { it::class } ?: undeclaredVariables[variable.name] ?: type
            }
            if (type != expectedType) {
                throw VariableMutationException(
                    "Cannot set variable '${variable.name}' with type ${type.simpleName}; " +
                        "its declared type is ${expectedType.simpleName}"
                )
            }
        }
    }

    private fun releaseDeclaration(variables: Array<out Variable>, declaration: Any) {
        variables.forEach { variable ->
            if (pendingDeclarations[variable.name] === declaration) {
                pendingDeclarations.remove(variable.name)
            }
        }
    }

    private fun removeVariableInternal(vararg names: String) {
        val existingVariables = synchronized(lock) {
            val existingVariables = variables.filter { names.contains(it.key) }
            existingVariables.forEach { existing ->
                declaredVariableNames.remove(existing.key)
                undeclaredVariables[existing.key] = existing.value::class
                variables.remove(existing.key)
            }
            existingVariables
        }

        snapshot(declarationObservers).forEach { observer ->
            existingVariables.forEach { (_, variable) ->
                observer.onUndeclared(variable)
            }
        }
    }

    private fun replaceAllInternal(vararg newVariables: Variable) {
        val namesToKeep = newVariables.mapTo(mutableSetOf()) { it.name }
        val namesToRemove = synchronized(lock) {
            validateVariableTypes(newVariables)
            variables.keys.filterNot { it in namesToKeep }
        }

        namesToRemove.forEach { removeVariableInternal(it) }
        newVariables.forEach { putOrUpdateInternal(arrayOf(it)) }
    }

    /**
     * Allows to track requests to defined or not yet defined variables.
     * Also subscribe on requests in internal controllers recursively.
     */
    public fun addVariableRequestObserver(observer: VariableRequestObserver) {
        synchronized(lock) { externalVariableRequestObservers.add(observer) }
        internalVariableController?.addVariableRequestObserver(observer)
    }

    /**
     * Removes observer from this instance and internal controllers recursively.
     */
    public fun removeVariableRequestObserver(observer: VariableRequestObserver) {
        synchronized(lock) { externalVariableRequestObservers.remove(observer) }
        internalVariableController?.removeVariableRequestObserver(observer)
    }

    /**
     * Captures all variables from this instance and internal controllers recursively.
     */
    public fun captureAllVariables(): List<Variable> {
        return snapshot(variables.values) +
            (internalVariableController?.captureAllVariables() ?: emptyList())
    }

    internal fun addDeclarationObserver(observer: DeclarationObserver) {
        synchronized(lock) { declarationObservers.add(observer) }
        internalVariableController?.addDeclarationObserver(observer)
    }

    internal fun removeDeclarationObserver(observer: DeclarationObserver) {
        synchronized(lock) { declarationObservers.remove(observer) }
        internalVariableController?.removeDeclarationObserver(observer)
    }

    internal fun addVariableObserver(observer: (Variable) -> Unit) {
        snapshot(variables.values).forEach {
            it.addObserver(observer)
        }
        internalVariableController?.addVariableObserver(observer)
    }

    internal fun removeVariablesObserver(observer: (Variable) -> Unit) {
        snapshot(variables.values).forEach {
            it.removeObserver(observer)
        }
        internalVariableController?.removeVariablesObserver(observer)
    }

    internal fun receiveVariablesUpdates(observer: (Variable) -> Unit) {
        snapshot(variables.values).forEach {
            observer.invoke(it)
        }
        internalVariableController?.receiveVariablesUpdates(observer)
    }

    private fun <T> snapshot(list: Collection<T>): List<T> = synchronized(lock) {
        list.toList()
    }
}
