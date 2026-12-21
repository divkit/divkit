package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.di.DivLocalScope
import com.yandex.div.compose.di.Names
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivSightAction
import com.yandex.div.runtime.action.DivBlock
import com.yandex.div.runtime.action.DivBlockLocator
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.variable.VariableSource
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named

/**
 * Context of the element that triggered the action, including its available action scopes.
 */
@DivLocalScope
@Inject
public class DivActionHandlingContext internal constructor(
    @param:Named(Names.CARD_ID)
    public val cardId: String,
    public val expressionResolver: ExpressionResolver,
    public val variableSource: VariableSource,
    private val locatorFactory: ActionBlockLocatorFactory,
    private val reporter: DivReporter,
    internal val scopeSearchResolver: ExpressionResolver = expressionResolver,
    private val actionOwner: DivBase? = null,
    private val actionNamespace: String? = null,
) {
    internal val originExpressionResolver: ExpressionResolver
        get() = expressionResolver

    // How many times each limited sight action of this scope has been logged.
    internal val sightActionCounts = mutableMapOf<DivSightAction, Int>()

    internal fun findVariableSource(scopeId: String?): VariableSource? =
        if (scopeId == null) variableSource else findScope(scopeId)?.variableSource

    internal fun findScope(scopeId: String): DivBlock? {
        // The scope ID is the target itself; do not use the locator's missing-scope fallback.
        val target = createBlockLocator().findTarget(
            divId = scopeId,
            scopeId = null,
            actionResolver = scopeSearchResolver,
            matches = { true },
        )
        val error = target.exceptionOrNull()
        if (error != null) {
            reporter.reportError(
                IllegalArgumentException("Failed to resolve action scope '$scopeId'", error)
            )
        }
        return target.getOrNull()
    }

    internal fun createBlockLocator(useRenderedStates: Boolean = false): DivBlockLocator =
        locatorFactory.create(useRenderedStates, actionOwner, actionNamespace)

    /**
     * Adds an evaluation resolver while preserving the source scope used to locate nearby targets.
     */
    internal fun wrap(
        resolver: ExpressionResolver = expressionResolver,
        actionOwner: DivBase? = this.actionOwner,
        actionNamespace: String? = this.actionNamespace,
    ): DivActionHandlingContext {
        if (resolver === expressionResolver &&
            actionOwner === this.actionOwner &&
            actionNamespace == this.actionNamespace
        ) {
            return this
        }
        return DivActionHandlingContext(
            cardId = cardId,
            expressionResolver = resolver,
            variableSource = variableSource,
            locatorFactory = locatorFactory,
            reporter = reporter,
            scopeSearchResolver = scopeSearchResolver,
            actionOwner = actionOwner,
            actionNamespace = actionNamespace,
        )
    }
}
