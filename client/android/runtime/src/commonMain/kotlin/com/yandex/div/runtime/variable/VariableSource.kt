package com.yandex.div.runtime.variable

public typealias VariableRequestObserver = (String) -> Unit

public interface DeclarationObserver {
    public fun onDeclared(variable: Variable)

    public fun onUndeclared(variable: Variable)
}

public interface VariableSource {
    public fun getMutableVariable(name: String): Variable?

    public fun observeDeclaration(observer: DeclarationObserver)

    public fun observeVariables(observer: (Variable) -> Unit)

    public fun receiveVariablesUpdates(observer: (Variable) -> Unit)

    public fun removeDeclarationObserver(observer: DeclarationObserver)

    public fun removeVariablesObserver(observer: (Variable) -> Unit)
}

internal class MultiVariableSource(
    private val variableController: DivVariableController,
    private val variableRequestObserver: VariableRequestObserver,
) : VariableSource {

    override fun getMutableVariable(name: String): Variable? {
        variableRequestObserver.invoke(name)
        return variableController.get(name)
    }

    override fun observeDeclaration(observer: DeclarationObserver) {
        variableController.addDeclarationObserver(observer)
    }

    override fun removeDeclarationObserver(observer: DeclarationObserver) {
        variableController.removeDeclarationObserver(observer)
    }

    override fun observeVariables(observer: (Variable) -> Unit) {
        variableController.addVariableObserver(observer)
    }

    override fun removeVariablesObserver(observer: (Variable) -> Unit) {
        variableController.removeVariablesObserver(observer)
    }

    override fun receiveVariablesUpdates(observer: (Variable) -> Unit) {
        variableController.receiveVariablesUpdates(observer)
    }
}
