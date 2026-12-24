package com.yandex.div.compose.async

import com.yandex.div.compose.DivContext
import com.yandex.div.compose.context.DivViewContext
import com.yandex.div.compose.context.PreparedViewContext
import com.yandex.div.compose.context.initializer
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.expressions.DivComposeExpressionResolver
import com.yandex.div.compose.state.pathId
import com.yandex.div.compose.state.resolveActiveState
import com.yandex.div.compose.utils.children
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.Div
import com.yandex.div.model.DivBackground
import com.yandex.div.model.DivData
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivTrigger
import com.yandex.div.model.DivVariable
import com.yandex.div.model.expression.ConstantExpression
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.expression.StringConstantExpression
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal object DivRenderPreparation {
    suspend fun prepare(context: DivContext, data: DivData, prepared: PreparedViewContext) {
        val defaultDispatcher = context.component.defaultDispatcher
        val roots = withContext(defaultDispatcher) { describeRoots(data) }
        if (roots.none { it.second.hasExpressions() }) return

        val snapshot = withContext(Dispatchers.Main.immediate) {
            capture(context, data, roots, prepared)
        } ?: return
        val evaluated = withContext(defaultDispatcher) {
            snapshot.scopes.map { scope ->
                scope to scope.expressions.mapNotNull { (plan, variables) ->
                    currentCoroutineContext().ensureActive()
                    plan.evaluate(variables)
                }
            }
        }
        withContext(Dispatchers.Main.immediate) {
            currentCoroutineContext().ensureActive()
            val current = context.component.viewContextStorage.get(data)
            val stillCurrent = current === snapshot.viewContext ||
                current == null && prepared.contains(snapshot.viewContext)
            if (stillCurrent && snapshot.viewContext.component.states.value === snapshot.states) {
                evaluated.forEach { (scope, values) ->
                    scope.resolver.installPreparedExpressions(scope.generation, values)
                }
            }
        }
    }

    private fun capture(
        context: DivContext,
        data: DivData,
        roots: List<Pair<DivData.State, Node>>,
        prepared: PreparedViewContext,
    ): Snapshot? {
        val viewContext = context.component.viewContextStorage.get(data)
            ?: prepared.getOrCreate(context.component.viewContextFactory, data)
            ?: return null
        val states = viewContext.component.states.value
        val state = viewContext.activeRootState
        val root = roots.firstOrNull { it.first === state }?.second
        val scopes =
            mutableMapOf<DivComposeExpressionResolver, MutableMap<String, PreparedExpressionPlan>>()
        if (root != null) {
            collectScopes(
                root,
                viewContext.rootLocalComponent,
                viewContext,
                DivStatePath.fromState(checkNotNull(state).stateId),
                scopes,
            )
        }
        val inputs = scopes.mapNotNull { (resolver, plans) ->
            val readInput = resolver.expressionPreparationInput
            val expressions = plans.values.mapNotNull { plan ->
                plan.snapshot(readInput)?.let { plan to it }
            }
            if (expressions.isEmpty()) null else Scope(resolver, resolver.expressionPreparationGeneration, expressions)
        }
        return Snapshot(viewContext, states, inputs)
    }

    private fun collectScopes(
        node: Node,
        parent: DivLocalComponent,
        context: DivViewContext,
        path: DivStatePath,
        scopes: MutableMap<
            DivComposeExpressionResolver,
            MutableMap<String, PreparedExpressionPlan>,
        >,
    ) {
        if (!node.hasExpressions()) return
        val component = context.getOwnComponent(node.div.value(), parent)
        if (node.expressions.isNotEmpty()) {
            val expressions = scopes.getOrPut(component.expressionResolver) { linkedMapOf() }
            node.expressions.forEach { expressions[it.rawExpression] = it }
        }
        if (node.div is Div.State) {
            val stateData = node.div.value
            val defaultStateId = stateData.defaultStateId
            if (stateData.stateIdVariable != null ||
                defaultStateId != null && !defaultStateId.isLiteral
            ) {
                return
            }
            val state = stateData.resolveActiveState(component.expressionResolver, component.stateStorage, path)
                ?: return
            val child = node.children.firstOrNull { it.div === state.div } ?: return
            val childPath = path.append(stateData.pathId.orEmpty(), state.stateId, state.stateId)
            collectScopes(child, component, context, childPath, scopes)
        } else {
            node.children.forEach { collectScopes(it, component, context, path, scopes) }
        }
    }

    private suspend fun describeRoots(data: DivData): List<Pair<DivData.State, Node>> {
        if (!hasConstantInitializers(data.variables, data.variableTriggers)) {
            return emptyList()
        }
        val customFunctions = !data.functions.isNullOrEmpty()
        return data.states.mapNotNull { state ->
            describe(state.div, customFunctions)?.let { state to it }
        }
    }

    private suspend fun describe(div: Div, inheritedFunctions: Boolean): Node? {
        currentCoroutineContext().ensureActive()
        val base = div.value()
        if (!hasConstantInitializers(base.variables, base.variableTriggers)) {
            return null
        }
        val customFunctions = inheritedFunctions || !base.functions.isNullOrEmpty()
        val expressions = if (customFunctions) emptyList() else expressionsOf(div)
            .filterIsInstance<MutableExpression<*, *>>()
            .map { it.rawExpression }.distinct().mapNotNull(PreparedExpressionPlan::create)
        val children = div.children().mapNotNull { describe(it, customFunctions) }
        return Node(div, expressions, children)
    }

    // A scope created before binding must not freeze values read by initializers or trigger modes.
    private fun hasConstantInitializers(
        variables: List<DivVariable>?,
        triggers: List<DivTrigger>?,
    ): Boolean =
        variables.orEmpty().all { it !is DivVariable.Property && it.initializer.isLiteral } &&
            triggers.orEmpty().all { it.mode is ConstantExpression<*> }

    /** Typed getters survive R8; custom functions, builders and non-scalar values keep the normal path. */
    private fun expressionsOf(div: Div): List<Expression<*>?> = buildList {
        val base = div.value()
        addAll(listOf(base.visibility, base.alpha, base.alignmentHorizontal, base.alignmentVertical,
            base.columnSpan, base.rowSpan, base.reuseId))
        for (size in listOf(base.width, base.height)) {
            if (size is DivSize.Fixed) addAll(listOf(size.value.value, size.value.unit))
        }
        addInsets(base.margins)
        addInsets(base.paddings)
        base.background.orEmpty().forEach { background ->
            if (background is DivBackground.Solid) add(background.value.color)
        }
        when (div) {
            is Div.Text -> with(div.value) {
                addAll(listOf(text, textColor, focusedTextColor, fontSize, fontFamily, fontWeight, fontWeightValue,
                    fontSizeUnit, letterSpacing, lineHeight, maxLines, minHiddenLines, textAlignmentHorizontal,
                    textAlignmentVertical, selectable, tightenWidth, truncate, truncatePolicy, underline, strike))
                ranges.orEmpty().forEach { range ->
                    addAll(listOf(range.start, range.end, range.textColor, range.fontSize, range.fontFamily,
                        range.fontWeight, range.fontWeightValue, range.letterSpacing, range.lineHeight))
                }
            }
            is Div.Container -> with(div.value) {
                addAll(listOf(orientation, layoutMode, contentAlignmentHorizontal, contentAlignmentVertical,
                    itemSpacing, lineSpacing, clipToBounds))
            }
            is Div.Image -> add(div.value.imageUrl)
            else -> Unit
        }
    }

    private fun MutableList<Expression<*>?>.addInsets(insets: DivEdgeInsets?) {
        insets ?: return
        addAll(listOf(insets.left, insets.top, insets.right, insets.bottom, insets.start, insets.end, insets.unit))
    }

    private class Node(val div: Div, val expressions: List<PreparedExpressionPlan>, val children: List<Node>) {
        private val hasExpressions = expressions.isNotEmpty() || children.any { it.hasExpressions() }
        fun hasExpressions(): Boolean = hasExpressions
    }

    private class Snapshot(
        val viewContext: DivViewContext,
        val states: List<DivData.State>,
        val scopes: List<Scope>,
    )

    private class Scope(
        val resolver: DivComposeExpressionResolver,
        val generation: Int,
        val expressions: List<Pair<PreparedExpressionPlan, Map<String, Any>>>,
    )
}

private val Expression<*>?.isLiteral: Boolean
    get() = this is ConstantExpression<*> || this is StringConstantExpression
