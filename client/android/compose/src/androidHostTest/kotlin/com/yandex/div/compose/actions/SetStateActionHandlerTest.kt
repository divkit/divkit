package com.yandex.div.compose.actions

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createStateStorage
import com.yandex.div.compose.state.PermanentStateStorage
import com.yandex.div.compose.tooltips.DivTooltipShowDecision
import com.yandex.div.compose.tooltips.TooltipStateStorage
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.DivAction
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.setStateAction
import com.yandex.div.test.model.text
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
class SetStateActionHandlerTest {
    private val actionHandlerEnvironment = ActionHandlerEnvironment()
    private val permanentStateStorage = PermanentStateStorage()
    private val cardData = data(text(text = "Root"))
    private val stateStorage = newStateStorage()

    private val reporter: TestReporter
        get() = actionHandlerEnvironment.reporter

    private val variableController: DivVariableController
        get() = actionHandlerEnvironment.variableController

    private val rootPath = DivStatePath.fromState(0L)

    @BeforeTest
    fun setUp() {
        actionHandlerEnvironment.init(
            setStateActionHandler = SetStateActionHandler(
                reporter = reporter,
                stateStorage = stateStorage,
                tooltipStateStorage = TooltipStateStorage(
                    cardId = cardData.logId,
                    tooltipRestrictor = { DivTooltipShowDecision(allowsShow = true) },
                ),
                viewContextStorage = mock(),
                data = cardData,
            )
        )
    }

    @Test
    fun `typed action sets active state`() {
        handle(action(typed = setStateAction("0/menu/main")))

        assertEquals("main", stateStorage.getActiveState(rootPath, "menu"))
    }

    @Test
    fun `typed action sets nested active state`() {
        handle(action(typed = setStateAction("0/menu/main/footer/compact")))

        val parentPath = DivStatePath.parse("0/menu/main")
        assertEquals("compact", stateStorage.getActiveState(parentPath, "footer"))
    }

    @Test
    fun `typed action overrides previously set state`() {
        handle(action(typed = setStateAction("0/menu/main")))
        handle(action(typed = setStateAction("0/menu/details")))

        assertEquals("details", stateStorage.getActiveState(rootPath, "menu"))
    }

    @Test
    fun `typed action evaluates stateId expression`() {
        variableController.declare(Variable.StringVariable("target", "main"))

        handle(action(typed = setStateAction(expression("0/menu/@{target}"))))

        assertEquals("main", stateStorage.getActiveState(rootPath, "menu"))
    }

    @Test
    fun `div-action sets active state`() {
        handle(action(url = "div-action://set_state?state_id=0/menu/main"))

        assertEquals("main", stateStorage.getActiveState(rootPath, "menu"))
    }

    @Test
    fun `div-action with temporary=false sets active state`() {
        handle(action(url = "div-action://set_state?state_id=0/menu/main&temporary=false"))

        assertEquals("main", stateStorage.getActiveState(rootPath, "menu"))
    }

    @Test
    fun `typed action with temporary=false sets permanent state`() {
        handle(action(typed = setStateAction("0/menu/main", temporary = false)))

        assertEquals("main", permanentState(divId = "menu"))
    }

    @Test
    fun `typed action does not set permanent state by default`() {
        handle(action(typed = setStateAction("0/menu/main")))

        assertNull(permanentState(divId = "menu"))
    }

    @Test
    fun `div-action with temporary=false sets permanent state`() {
        handle(action(url = "div-action://set_state?state_id=0/menu/main&temporary=false"))

        assertEquals("main", permanentState(divId = "menu"))
    }

    @Test
    fun `div-action does not set permanent state by default`() {
        handle(action(url = "div-action://set_state?state_id=0/menu/main"))

        assertNull(permanentState(divId = "menu"))
    }

    @Test
    fun `typed action notifies bound variable setter`() {
        val received = mutableListOf<String>()
        stateStorage.bindStateIdVariable(rootPath, "menu") { received.add(it) }

        handle(action(typed = setStateAction("0/menu/main")))

        assertEquals(listOf("main"), received)
    }

    @Test
    fun `error on malformed path - non-numeric top level`() {
        reporter.failOnError = false

        handle(action(typed = setStateAction("abc/menu/main")))

        assertEquals("Invalid set_state path: abc/menu/main", reporter.lastError)
        assertNull(stateStorage.getActiveState(rootPath, "menu"))
    }

    @Test
    fun `error on path without root state id when no shown tooltip has the state`() {
        reporter.failOnError = false

        handle(action(typed = setStateAction("menu/main")))

        assertEquals("State 'menu/main' is not found in shown tooltips", reporter.lastError)
        assertNull(stateStorage.getActiveState(rootPath, "menu"))
    }

    @Test
    fun `error on path with empty state id`() {
        reporter.failOnError = false

        handle(action(typed = setStateAction("0/menu/")))

        assertEquals("Empty state id in set_state path: 0/menu/", reporter.lastError)
        assertNull(stateStorage.getActiveState(rootPath, "menu"))
    }

    @Test
    fun `error on path without root state id and with empty state id`() {
        reporter.failOnError = false

        handle(action(typed = setStateAction("menu/")))

        assertEquals("Empty state id in set_state path: menu/", reporter.lastError)
    }

    @Test
    fun `div-action error on malformed path`() {
        reporter.failOnError = false

        handle(action(url = "div-action://set_state?state_id=abc"))

        assertEquals("Invalid set_state path: abc", reporter.lastError)
    }

    private fun handle(action: DivAction) = actionHandlerEnvironment.handle(action)

    private fun permanentState(divId: String): String? = newStateStorage().getPermanentState(rootPath, divId)

    private fun newStateStorage() = createStateStorage(
        data = cardData,
        permanentStateStorage = permanentStateStorage,
    )
}
