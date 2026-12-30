package com.yandex.div.compose.actions

import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.model.DivAction
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.customAction
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.text
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.uriExpression
import com.yandex.div.test.model.variable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class DivActionHandlingContextTest : ComposeTestBase() {
    private val counter = Variable.StringVariable("counter", "before")
    private val errors = mutableListOf<Exception>()
    private val externalActionHandler = RecordingActionHandler()

    private val configuration = divConfiguration {
        actionHandler = externalActionHandler
        reporter = object : DivReporter() {
            override fun reportError(e: Exception) {
                errors.add(e)
            }
        }
        variableController = DivVariableController().apply { declare(counter) }
    }

    private val divContext = createDivContext(configuration)

    private val setCounter = action(
        scopeId = "target",
        typed = setVariableAction("counter", typedValue("after")),
    )

    private val scopedCustomAction = action(scopeId = "target", typed = customAction())

    private val firstTarget = text(
        id = "target",
        text = "First",
        variables = listOf(variable("counter", "first")),
    )

    private val secondTarget = text(
        id = "target",
        text = "Second",
        variables = listOf(variable("counter", "second")),
    )

    private val ambiguousView by lazy {
        val card = data(container(items = listOf(firstTarget, secondTarget)))
        divContext.getViewContext(card).apply {
            getOwnComponent(firstTarget.value(), rootLocalComponent)
            getOwnComponent(secondTarget.value(), rootLocalComponent)
        }
    }

    private val nearTarget = text(
        id = "target",
        text = "First",
        variables = listOf(variable("counter", 100L)),
    )

    private val farTarget = text(
        id = "target",
        text = "Second",
        variables = listOf(variable("counter", 200L)),
    )

    private val sourceBranch = container(
        variables = listOf(variable("branch", "first")),
        items = listOf(nearTarget),
    )

    private val propertySetterView by lazy {
        val card = data(container(items = listOf(sourceBranch, farTarget)))
        divContext.getViewContext(card).apply {
            val source = getOwnComponent(sourceBranch.value(), rootLocalComponent)
            getOwnComponent(nearTarget.value(), source)
            getOwnComponent(farTarget.value(), rootLocalComponent)
        }
    }

    private val propertySource by lazy {
        propertySetterView.run { getOwnComponent(sourceBranch.value(), rootLocalComponent) }
    }

    private val nearScope by lazy {
        propertySetterView.getOwnComponent(nearTarget.value(), propertySource)
    }

    private val farScope by lazy {
        propertySetterView.run { getOwnComponent(farTarget.value(), rootLocalComponent) }
    }

    @Test
    fun `missing scope reports a target not found error`() {
        handleActionWithMissingScope()

        assertScopeError("Element with id 'target' not found")
    }

    @Test
    fun `missing scope leaves the origin counter unchanged`() {
        handleActionWithMissingScope()

        assertEquals("before", counter.getValue())
    }

    @Test
    fun `ambiguous scope reports an ambiguous target error`() {
        handleActionWithAmbiguousScope()

        assertScopeError("Element with id 'target' is ambiguous")
    }

    @Test
    fun `ambiguous scope leaves the origin counter unchanged`() {
        handleActionWithAmbiguousScope()

        assertEquals("before", counter.getValue())
    }

    @Test
    fun `ambiguous scope leaves both target counters unchanged`() {
        handleActionWithAmbiguousScope()

        val root = ambiguousView.rootLocalComponent
        val first = ambiguousView.getOwnComponent(firstTarget.value(), root)
        val second = ambiguousView.getOwnComponent(secondTarget.value(), root)
        assertEquals("first", first.counterValue())
        assertEquals("second", second.counterValue())
    }

    @Test
    fun `scoped URL updates the target and reports the source action data`() {
        val target = text(
            id = "target",
            text = "Target",
            variables = listOf(variable("counter", "scope")),
        )
        val view = divContext.getViewContext(data(container(items = listOf(target))))
        val source = view.rootLocalComponent
        val targetComponent = view.getOwnComponent(target.value(), source)
        val scopedAction = DivAction(
            scopeId = constant("target"),
            logId = expression("@{counter}"),
            logUrl = uriExpression("https://example.com/log/@{counter}"),
            referer = uriExpression("https://example.com/referer/@{counter}"),
            url = uriExpression("div-action://set_variable?name=counter&value=updated_@{counter}"),
        )

        source.actionHandler.handle(
            context = source.actionHandlingContext,
            action = scopedAction,
            source = DivActionSource.EXTERNAL,
        )

        val (context, triggeredAction) = externalActionHandler.triggeredActions.single()
        assertSame(source.actionHandlingContext, context)
        assertEquals(
            actionData(
                id = "before",
                source = DivActionSource.EXTERNAL,
                url = "div-action://set_variable?name=counter&value=updated_before",
                logUrl = "https://example.com/log/before",
                referer = "https://example.com/referer/before",
            ),
            triggeredAction,
        )
        assertEquals("updated_before", targetComponent.counterValue())
    }

    @Test
    fun `custom action with scope_id keeps the source context and gets the scope apart`() {
        val sourceDiv = text(
            id = "source",
            text = "Source",
            variables = listOf(variable("local", "from source")),
        )
        val target = text(
            id = "target",
            text = "Target",
            variables = listOf(variable("counter", "scope")),
        )
        val view = divContext.getViewContext(data(container(items = listOf(sourceDiv, target))))
        val source = view.getOwnComponent(sourceDiv.value(), view.rootLocalComponent)
        view.getOwnComponent(target.value(), view.rootLocalComponent)
        val customAction = action(
            scopeId = "target",
            payload = jsonObject("value" to "@{local}"),
            typed = customAction(),
        )

        source.actionHandler.handle(
            source.actionHandlingContext,
            customAction,
            DivActionSource.EXTERNAL,
        )

        val (context, action) = externalActionHandler.customActions.single()
        val payloadValue = expression(checkNotNull(action.payload).getString("value"))
            .evaluate(context.expressionResolver)
        assertEquals("from source", payloadValue)
        assertEquals(
            "scope",
            action.scopeVariableSource?.getMutableVariable("counter")?.getValue(),
        )
    }

    @Test
    fun `custom action with a missing scope is delivered without the scope`() {
        val root = divContext.getViewContext(data(text(text = "Origin"))).rootLocalComponent

        root.actionHandler.handle(
            root.actionHandlingContext,
            scopedCustomAction,
            DivActionSource.EXTERNAL,
        )

        val (context, action) = externalActionHandler.customActions.single()
        assertSame(root.actionHandlingContext, context)
        assertEquals(
            DivCustomActionData(
                id = null,
                payload = null,
                source = DivActionSource.EXTERNAL,
                scopeId = "target",
            ),
            action,
        )
    }

    @Test
    fun `property setter updates the nearest scope using new_value`() {
        handlePropertySetter()

        assertEquals(6L, nearScope.counterValue())
    }

    @Test
    fun `property setter leaves the farther scope unchanged`() {
        handlePropertySetter()

        assertEquals(200L, farScope.counterValue())
    }

    private fun handleActionWithMissingScope() {
        val root = divContext.getViewContext(data(text(text = "Origin"))).rootLocalComponent
        root.actionHandler.handle(root.actionHandlingContext, setCounter, DivActionSource.EXTERNAL)
    }

    private fun handleActionWithAmbiguousScope() {
        val root = ambiguousView.rootLocalComponent
        root.actionHandler.handle(root.actionHandlingContext, setCounter, DivActionSource.EXTERNAL)
    }

    private fun assertScopeError(expectedCause: String) {
        val error = errors.single()
        assertEquals("Failed to resolve action scope 'target'", error.message)
        assertEquals(expectedCause, error.cause?.message)
    }

    private fun DivLocalComponent.counterValue(): Any? {
        return expressionResolver.variableSource.getMutableVariable("counter")?.getValue()
    }

    private fun handlePropertySetter() {
        val root = propertySetterView.rootLocalComponent
        val context = propertySource.actionHandlingContext.wrap(
            propertySource.expressionResolver.withPropertyNewValueVariable("new_value", 5L)
        )
        val action = action(
            scopeId = "target",
            typed = setVariableAction("counter", typedValue(intExpression("@{new_value + 1}"))),
        )
        root.actionHandler.handle(context, action, DivActionSource.EXTERNAL)
    }
}

private class RecordingActionHandler : DivExternalActionHandler {
    val triggeredActions = mutableListOf<Pair<DivActionHandlingContext, DivActionData>>()
    val customActions = mutableListOf<Pair<DivActionHandlingContext, DivCustomActionData>>()

    override fun onActionTriggered(
        context: DivActionHandlingContext,
        action: DivActionData,
    ) {
        triggeredActions.add(context to action)
    }

    override fun handleCustomAction(
        context: DivActionHandlingContext,
        action: DivCustomActionData,
    ) {
        customActions.add(context to action)
    }
}
