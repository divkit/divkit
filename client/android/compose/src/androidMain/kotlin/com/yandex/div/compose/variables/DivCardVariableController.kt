package com.yandex.div.compose.variables

import androidx.annotation.MainThread
import com.yandex.div.compose.DivConfiguration
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.di.Names
import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.runtime.variable.VariableMutationException
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named

/**
 * Gives the application access to the variables of a single card.
 *
 * Variables are resolved in the card root scope: variables declared in `card.variables` first,
 * then variables of [DivConfiguration.variableController]. Variables declared on nested elements
 * are not reachable.
 *
 * The controller is bound to one card context. After [DivContext.clearViewContext] for that card
 * the controller is released: [get] returns `null` and [set] returns `false`.
 *
 * @see DivContext.getVariableController
 */
@ExperimentalApi
@DivViewScope
@Inject
public class DivCardVariableController internal constructor(
    @Named(Names.CARD_ID)
    private val cardId: String,
    @Named(Names.ROOT_LOCAL_COMPONENT)
    rootLocalComponent: Lazy<DivLocalComponent>,
    private val reporter: DivReporter,
) {
    // Dropped on release so that a controller kept by the application does not hold the card.
    private var rootLocalComponent: Lazy<DivLocalComponent>? = rootLocalComponent

    /**
     * Returns the variable visible in the card root scope, or `null` when it is not declared or
     * the controller is released.
     */
    public fun get(name: String): Variable? {
        return rootLocalComponent?.value?.variableProvider?.getVariable(name)
    }

    /**
     * Sets [value] to the variable [name]. [value] is parsed according to the variable type.
     *
     * @return `false` when the controller is released, the variable is not declared or [value]
     * cannot be parsed. The reason is reported to [DivReporter].
     */
    @MainThread
    public fun set(name: String, value: String): Boolean {
        val variableProvider = rootLocalComponent?.value?.variableProvider
        if (variableProvider == null) {
            reporter.reportError("Card '$cardId' is released, variable '$name' is not set")
            return false
        }

        val variable = variableProvider.getVariable(name)
        if (variable == null) {
            reporter.reportError("Variable '$name' is not declared in card '$cardId'")
            return false
        }

        return try {
            variable.set(value)
            true
        } catch (e: VariableMutationException) {
            reporter.reportError(VariableMutationException("Variable '$name' mutation failed!", e))
            false
        }
    }

    internal fun release() {
        rootLocalComponent = null
    }
}
