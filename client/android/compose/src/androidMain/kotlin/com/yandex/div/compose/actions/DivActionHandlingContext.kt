package com.yandex.div.compose.actions

import androidx.compose.runtime.MutableState
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.collection.CollectionItemScopeStorage
import com.yandex.div.compose.context.DivLocalComponentStorage
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.DivLocalScope
import com.yandex.div.compose.di.Names
import com.yandex.div.compose.state.DivStateStorage
import com.yandex.div.compose.tooltips.TooltipStateStorage
import com.yandex.div.internal.core.DivBlock
import com.yandex.div.internal.core.DivBlockLocator
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div2.DivData
import com.yandex.div2.DivSightAction
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named

/** Context of the element that triggered the action, including its available action scopes. */
@DivLocalScope
@Inject
public class DivActionHandlingContext internal constructor(
    @param:Named(Names.CARD_ID)
    public val cardId: String,
    public val expressionResolver: ExpressionResolver,
    private val localComponentStorage: DivLocalComponentStorage,
    private val collectionItemScopeStorage: CollectionItemScopeStorage,
    private val states: MutableState<List<DivData.State>>,
    private val stateStorage: DivStateStorage,
    private val tooltipStateStorage: TooltipStateStorage,
    private val reporter: DivReporter,
    @param:Named(Names.ROOT_LOCAL_COMPONENT)
    private val rootLocalComponent: Lazy<DivLocalComponent>,
    private val scopeSearchResolver: ExpressionResolver = expressionResolver,
) {
    internal val originExpressionResolver: ExpressionResolver
        get() = expressionResolver

    /** How many times each limited sight action of this scope has been logged. */
    internal val sightActionCounts = mutableMapOf<DivSightAction, Int>()

    internal fun findScopeResolver(scopeId: String?): ExpressionResolver? {
        if (scopeId == null) {
            return originExpressionResolver
        }
        // The scope ID is the target itself; do not use the locator's missing-scope fallback.
        val target = DivBlockLocator(createSearchEnvironment()).findTarget(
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
        return target.getOrNull()?.expressionResolver
    }

    /**
     * Finds the element with [divId] in the scope of the element with [scopeId], that is among that
     * element and its descendants, and returns what [target] gives for it. The elements [target]
     * gives null for do not count. Of several such elements the locator takes the one nearest to
     * the source of the action; when none is nearer than the others, the id is ambiguous.
     *
     * Without [scopeId] the result is [unscoped]. So it is for a missing scope, which is reported
     * as a warning: the action then works as without `scope_id`. An ambiguous scope and a missing
     * or an ambiguous element are reported as errors and give null.
     */
    internal fun <T : Any> findInScope(
        divId: String,
        scopeId: String?,
        unscoped: () -> T?,
        target: (DivBlock) -> T?,
    ): T? {
        if (scopeId == null) return unscoped()

        var isScopeMissing = false
        val block = DivBlockLocator(createSearchEnvironment()).findTarget(
            divId = divId,
            scopeId = scopeId,
            actionResolver = scopeSearchResolver,
            matches = { target(it) != null },
            reportWarning = {
                isScopeMissing = true
                reporter.reportWarning(it.message.orEmpty())
            },
        )
        if (isScopeMissing) return unscoped()

        block.exceptionOrNull()?.let { reporter.reportError(it.message.orEmpty()) }
        return block.getOrNull()?.let(target)
    }

    private fun createSearchEnvironment() = ComposeDivBlockSearchEnvironment(
        state = stateStorage.getActiveRootState(states.value),
        rootComponent = rootLocalComponent,
        localComponents = localComponentStorage,
        collectionItems = collectionItemScopeStorage,
        stateStorage = stateStorage,
        tooltipStateStorage = tooltipStateStorage,
    )

    /**
     * Adds an evaluation resolver while preserving the source scope used to locate nearby targets.
     */
    internal fun wrap(resolver: ExpressionResolver): DivActionHandlingContext {
        if (resolver === originExpressionResolver) {
            return this
        }
        return DivActionHandlingContext(
            cardId = cardId,
            expressionResolver = resolver,
            localComponentStorage = localComponentStorage,
            collectionItemScopeStorage = collectionItemScopeStorage,
            states = states,
            stateStorage = stateStorage,
            tooltipStateStorage = tooltipStateStorage,
            reporter = reporter,
            rootLocalComponent = rootLocalComponent,
            scopeSearchResolver = scopeSearchResolver,
        )
    }
}
