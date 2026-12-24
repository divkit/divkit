package com.yandex.div.compose.actions

import androidx.test.core.app.ApplicationProvider.getApplicationContext
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.DivConfiguration
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.actionData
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
import org.junit.runner.RunWith
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.same
import org.mockito.kotlin.verify
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivActionHandlingContextTest {
    private val reporter = mock<DivReporter>()
    private val counter = Variable.StringVariable("counter", "before")
    private val variableController = DivVariableController().apply { declare(counter) }
    private val externalActionHandler = mock<DivExternalActionHandler>()
    private val divContext = DivContext(
        getApplicationContext(),
        DivConfiguration(
            reporter = reporter,
            variableController = variableController,
            actionHandler = externalActionHandler,
        ),
    )

    private val setCounter = action(
        scopeId = "target",
        typed = setVariableAction("counter", typedValue("after")),
    )
    private val scopedCustomAction = action(scopeId = "target", typed = customAction())
    private val firstTarget = text(id = "target", text = "First", variables = listOf(variable("counter", "first")))
    private val secondTarget = text(id = "target", text = "Second", variables = listOf(variable("counter", "second")))
    private val ambiguousView by lazy {
        divContext.getViewContext(data(container(items = listOf(firstTarget, secondTarget)))).apply {
            getOwnComponent(firstTarget.value(), rootLocalComponent)
            getOwnComponent(secondTarget.value(), rootLocalComponent)
        }
    }
    private val nearTarget = text(id = "target", text = "First", variables = listOf(variable("counter", 100L)))
    private val farTarget = text(id = "target", text = "Second", variables = listOf(variable("counter", 200L)))
    private val sourceBranch = container(
        variables = listOf(variable("branch", "first")),
        items = listOf(nearTarget),
    )
    private val propertySetterView by lazy {
        divContext.getViewContext(data(container(items = listOf(sourceBranch, farTarget)))).apply {
            val source = getOwnComponent(sourceBranch.value(), rootLocalComponent)
            getOwnComponent(nearTarget.value(), source)
            getOwnComponent(farTarget.value(), rootLocalComponent)
        }
    }
    private val propertySource by lazy {
        propertySetterView.getOwnComponent(sourceBranch.value(), propertySetterView.rootLocalComponent)
    }
    private val nearScope by lazy { propertySetterView.getOwnComponent(nearTarget.value(), propertySource) }
    private val farScope by lazy {
        propertySetterView.getOwnComponent(farTarget.value(), propertySetterView.rootLocalComponent)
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
        assertEquals("first", first.expressionResolver.variableSource.getMutableVariable("counter")?.getValue())
        assertEquals("second", second.expressionResolver.variableSource.getMutableVariable("counter")?.getValue())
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

        val triggeredAction = argumentCaptor<DivActionData>()
        verify(externalActionHandler).onActionTriggered(
            same(source.actionHandlingContext),
            triggeredAction.capture(),
        )
        assertEquals(
            actionData(
                id = "before",
                source = DivActionSource.EXTERNAL,
                url = "div-action://set_variable?name=counter&value=updated_before",
                logUrl = "https://example.com/log/before",
                referer = "https://example.com/referer/before",
            ),
            triggeredAction.firstValue,
        )
        assertEquals(
            "updated_before",
            targetComponent.expressionResolver.variableSource.getMutableVariable("counter")?.getValue(),
        )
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

        source.actionHandler.handle(source.actionHandlingContext, customAction, DivActionSource.EXTERNAL)

        val context = argumentCaptor<DivActionHandlingContext>()
        val action = argumentCaptor<DivCustomActionData>()
        verify(externalActionHandler).handleCustomAction(context.capture(), action.capture())
        val payloadValue = expression(checkNotNull(action.firstValue.payload).getString("value"))
            .evaluate(context.firstValue.expressionResolver)
        assertEquals("from source", payloadValue)
        assertEquals(
            "scope",
            action.firstValue.scopeVariableSource?.getMutableVariable("counter")?.getValue(),
        )
    }

    @Test
    fun `custom action with a missing scope is delivered without the scope`() {
        val root = divContext.getViewContext(data(text(text = "Origin"))).rootLocalComponent

        root.actionHandler.handle(root.actionHandlingContext, scopedCustomAction, DivActionSource.EXTERNAL)

        verify(externalActionHandler).handleCustomAction(
            same(root.actionHandlingContext),
            eq(DivCustomActionData(id = null, payload = null, source = DivActionSource.EXTERNAL, scopeId = "target")),
        )
    }

    @Test
    fun `property setter updates the nearest scope using new_value`() {
        handlePropertySetter()

        assertEquals(6L, nearScope.expressionResolver.variableSource.getMutableVariable("counter")?.getValue())
    }

    @Test
    fun `property setter leaves the farther scope unchanged`() {
        handlePropertySetter()

        assertEquals(200L, farScope.expressionResolver.variableSource.getMutableVariable("counter")?.getValue())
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
        val error = argumentCaptor<Exception>()
        verify(reporter).reportError(error.capture())
        assertEquals("Failed to resolve action scope 'target'", error.firstValue.message)
        assertEquals(expectedCause, error.firstValue.cause?.message)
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
