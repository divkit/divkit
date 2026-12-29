package com.yandex.div.compose.actions

import com.yandex.div.core.state.DivStatePath
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.setStateAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SetStateActionHandlerTest : ActionHandlerTestBase() {
    private val stateStorage = root.stateStorage
    private val rootPath = DivStatePath.fromState(0L)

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
}
