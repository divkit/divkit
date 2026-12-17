package com.yandex.div.compose.state

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.createExpressionResolver
import com.yandex.div.compose.createStateStorage
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivStateResolutionTest {
    private val permanentStateStorage = PermanentStateStorage()
    private val cardData = data(text(text = "Card"))
    private val variableController = DivVariableController()
    private val resolver = createExpressionResolver(variableController = variableController)
    private val rootPath = DivStatePath.fromState(0L)
    private val divState = state(
        id = "menu",
        defaultStateId = constant("first"),
        states = listOf(
            state(stateId = "first"),
            state(stateId = "second"),
            state(stateId = "third"),
        )
    ).value

    @Test
    fun `permanent state has priority over defaultStateId`() {
        newStorage().setActiveState(DivStatePath.parse("0/menu/second"), temporary = false)

        val activeState = divState.resolveActiveState(resolver, newStorage(), rootPath)

        assertEquals("second", activeState?.stateId)
    }

    @Test
    fun `temporary state has priority over permanent state`() {
        newStorage().setActiveState(DivStatePath.parse("0/menu/second"), temporary = false)
        val storage = newStorage()

        storage.setActiveState(DivStatePath.parse("0/menu/third"))

        val activeState = divState.resolveActiveState(resolver, storage, rootPath)
        assertEquals("third", activeState?.stateId)
    }

    @Test
    fun `permanent state has priority over stateIdVariable that has not taken it over`() {
        variableController.declare(Variable.StringVariable("menu_state", "first"))
        val boundState = state(
            id = "menu",
            stateIdVariable = "menu_state",
            states = divState.states,
        ).value
        newStorage().setActiveState(DivStatePath.parse("0/menu/second"), temporary = false)

        val activeState = boundState.resolveActiveState(resolver, newStorage(), rootPath)

        assertEquals("second", activeState?.stateId)
    }

    @Test
    fun `stateIdVariable that has been changed has priority over permanent state`() {
        val stateVar = Variable.StringVariable("menu_state", "first")
        variableController.declare(stateVar)
        val boundState = state(
            id = "menu",
            stateIdVariable = "menu_state",
            states = divState.states,
        ).value
        newStorage().setActiveState(DivStatePath.parse("0/menu/second"), temporary = false)
        stateVar.set("third")

        val activeState = boundState.resolveActiveState(resolver, newStorage(), rootPath)

        assertEquals("third", activeState?.stateId)
    }

    private fun newStorage() = createStateStorage(
        data = cardData,
        permanentStateStorage = permanentStateStorage,
    )
}
