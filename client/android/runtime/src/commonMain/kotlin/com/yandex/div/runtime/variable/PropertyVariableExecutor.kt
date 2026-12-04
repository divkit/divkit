package com.yandex.div.runtime.variable

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.DivAction
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.expression.NoOpCloseable

/**
 * Executor for property variable get and set methods. It connects variable with entities of DivView
 * scope.
 */
@InternalApi
public interface PropertyVariableExecutor {
    /**
     * Evaluates property's value.
     *
     * @param getExpression expression from property's [com.yandex.div.model.PropertyVariable.get]
     * method
     * @return evaluated property value
     */
    public fun evaluate(getExpression: Expression<*>): Any

    /**
     * Subscribes to property's [com.yandex.div.model.PropertyVariable.get] expression
     * to notify about variable changes.
     *
     * @param getExpression expression from property's [com.yandex.div.model.PropertyVariable.get]
     * method
     * @param onChange callback notifying about variable changes
     * @return subscription to cancel
     */
    public fun observe(getExpression: Expression<*>, onChange: () -> Unit): AutoCloseable

    /**
     * Performs actions when setting new value to property variable.
     * Property doesn't keep its value, it's evaluated every time when [get] method is called.
     * So when [set] method is called, new value isn't assigned directly,
     * but actions from [com.yandex.div.model.PropertyVariable.set] are performed with it:
     *  - New value is temporarily assigned to variable with name [newValueVarName]
     *  - [actions] are executed. They can access new value via "@{new_value_variable_name}"
     *
     * @param propertyName name of the property for which the value is being set
     * @param newValueVarName name of fake variable for using in [DivAction] to get the new value
     * which is being set
     * @param actions list of [DivAction] to execute with new value
     * @param newValue new property variable value
     */
    public fun performSet(
        propertyName: String,
        newValueVarName: String,
        actions: List<DivAction>,
        newValue: Any,
    )

    public companion object {
        /**
         * Stub implementation of the [PropertyVariableExecutor] interface.
         *
         * Used when the real implementation is unavailable or not required.
         * All methods are no-op operations.
         */
        public val STUB: PropertyVariableExecutor = object : PropertyVariableExecutor {
            override fun evaluate(getExpression: Expression<*>): Any = Any()

            override fun observe(
                getExpression: Expression<*>,
                onChange: () -> Unit
            ): AutoCloseable = NoOpCloseable

            override fun performSet(
                propertyName: String,
                newValueVarName: String,
                actions: List<DivAction>,
                newValue: Any,
            ) = Unit
        }
    }
}
