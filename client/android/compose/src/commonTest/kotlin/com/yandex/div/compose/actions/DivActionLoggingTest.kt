package com.yandex.div.compose.actions

import com.yandex.div.compose.actionData
import com.yandex.div.compose.createLocalComponent
import com.yandex.div.model.DivAction
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.customAction
import com.yandex.div.test.model.disappearAction
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.menuItem
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.uriExpression
import com.yandex.div.test.model.visibilityAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class DivActionLoggingTest : ActionHandlerTestBase() {
    private val recorder = ActionRecorder()

    override val root = createLocalComponent {
        actionHandler = recorder
        reporter = this@DivActionLoggingTest.reporter
    }

    private val context = root.actionHandlingContext

    @Test
    fun `div-action action is logged before dispatch`() {
        val url = "div-action://set_variable?name=variable&value=value"
        val variable = Variable.StringVariable("variable", "before")
        variableController.declare(variable)
        recorder.onTrigger = { assertEquals("before", variable.getValue()) }

        root.actionHandler.handle(context, action(url = url), DivActionSource.TAP)

        assertLogged(actionData(source = DivActionSource.TAP, url = url))
        assertEquals("value", variable.getValue())
    }

    @Test
    fun `external action is logged before dispatch`() {
        root.actionHandler.handle(
            context = context,
            action = action(id = "action_id", url = "custom://action"),
            source = DivActionSource.TAP,
        )

        val data = actionData(
            id = "action_id",
            source = DivActionSource.TAP,
            url = "custom://action",
        )
        assertEquals(listOf(Logged(context, data), Handled(context, data)), recorder.events)
    }

    @Test
    fun `custom action is logged before dispatch`() {
        handle(action(id = "custom", typed = customAction()))

        assertEquals(
            listOf(
                Logged(context, actionData(id = "custom", source = DivActionSource.EXTERNAL)),
                CustomHandled(
                    context,
                    DivCustomActionData(
                        id = "custom",
                        payload = null,
                        source = DivActionSource.EXTERNAL,
                    ),
                ),
            ),
            recorder.events,
        )
    }

    @Test
    fun `disabled actions are not logged`() {
        handle(action(isEnabled = false, url = "custom://action"))

        assertEquals(emptyList(), recorder.events)
    }

    @Test
    fun `action without typed and url is logged`() {
        root.actionHandler.handle(
            context = context,
            action = action(
                logUrl = "https://divkit.tech/log/tap",
                referer = "https://divkit.tech/referer/card"
            ),
            source = DivActionSource.TAP,
        )

        assertLogged(
            actionData(
                logUrl = "https://divkit.tech/log/tap",
                referer = "https://divkit.tech/referer/card",
                source = DivActionSource.TAP
            )
        )
    }

    @Test
    fun `visibility action is logged with visibility source`() {
        root.actionHandler.handle(
            context = context,
            action = visibilityAction(
                id = "visible",
                referer = "https://divkit.tech/referer/card",
                url = "https://divkit.tech/log/visible"
            )
        )

        assertLogged(
            actionData(
                id = "visible",
                referer = "https://divkit.tech/referer/card",
                source = DivActionSource.VISIBILITY,
                url = "https://divkit.tech/log/visible"
            )
        )
    }

    @Test
    fun `disappear action is logged with disappear source`() {
        root.actionHandler.handle(
            context = context,
            action = disappearAction(
                id = "disappear",
                referer = "https://divkit.tech/referer/card",
                url = "https://divkit.tech/log/disappear"
            )
        )

        assertLogged(
            actionData(
                id = "disappear",
                referer = "https://divkit.tech/referer/card",
                source = DivActionSource.DISAPPEAR,
                url = "https://divkit.tech/log/disappear"
            )
        )
    }

    @Test
    fun `action is logged with resolved log_url`() {
        variableController.declare(Variable.StringVariable("value", "timer"))

        root.actionHandler.handle(
            context = context,
            action = DivAction(logUrl = uriExpression("https://divkit.tech/log/@{value}")),
            source = DivActionSource.TIMER,
        )

        assertLogged(
            actionData(
                logUrl = "https://divkit.tech/log/timer",
                source = DivActionSource.TIMER,
            )
        )
    }

    @Test
    fun `action list logs events in order with values from each dispatch`() {
        variableController.declare(Variable.StringVariable("value", "before"))
        val typed = setVariableAction("value", typedValue("after"))

        root.actionHandler.handle(
            context = context,
            actions = listOf(
                DivAction(
                    logId = expression("@{value}"),
                    logUrl = uriExpression("https://divkit.tech/log/@{value}"),
                    typed = typed
                ),
                DivAction(
                    logId = expression("@{value}"),
                    logUrl = uriExpression("https://divkit.tech/log/@{value}"),
                    url = uriExpression("https://divkit.tech/action/@{value}")
                )
            ),
            source = DivActionSource.TAP,
        )

        assertLogged(
            actionData(
                id = "before",
                logUrl = "https://divkit.tech/log/before",
                source = DivActionSource.TAP
            ),
            actionData(
                id = "after",
                logUrl = "https://divkit.tech/log/after",
                source = DivActionSource.TAP,
                url = "https://divkit.tech/action/after"
            )
        )
    }

    @Test
    fun `action is logged before menu is shown`() {
        val menu = action(
            id = "menu",
            menuItems = listOf(menuItem(text = "Item", action = action()))
        )
        recorder.onTrigger = { assertNull(root.actionMenuHolder.expandedMenuAction) }

        root.actionHandler.handle(context, menu, DivActionSource.TAP)

        assertLogged(actionData(id = "menu"))
        assertSame(menu, root.actionMenuHolder.expandedMenuAction)
    }

    private fun assertLogged(vararg actions: DivActionData) {
        assertEquals(
            actions.map { Logged(context, it) },
            recorder.events.filterIsInstance<Logged>()
        )
    }

    private sealed interface Event

    private data class Logged(
        val context: DivActionHandlingContext,
        val action: DivActionData,
    ) : Event

    private data class Handled(
        val context: DivActionHandlingContext,
        val action: DivActionData,
    ) : Event

    private data class CustomHandled(
        val context: DivActionHandlingContext,
        val action: DivCustomActionData,
    ) : Event

    private class ActionRecorder : DivExternalActionHandler {
        val events = mutableListOf<Event>()
        var onTrigger: () -> Unit = {}

        override fun onActionTriggered(
            context: DivActionHandlingContext,
            action: DivActionData,
        ) {
            onTrigger()
            events.add(Logged(context, action))
        }

        override fun handle(
            context: DivActionHandlingContext,
            action: DivActionData,
        ) {
            events.add(Handled(context, action))
        }

        override fun handleCustomAction(
            context: DivActionHandlingContext,
            action: DivCustomActionData,
        ) {
            events.add(CustomHandled(context, action))
        }
    }
}
