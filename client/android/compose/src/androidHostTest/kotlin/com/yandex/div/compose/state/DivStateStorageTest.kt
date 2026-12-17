package com.yandex.div.compose.state

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createStateStorage
import com.yandex.div.compose.mockLocalComponent
import com.yandex.div.compose.tooltips.tooltipStateNamespace
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.DivData
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.data
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
class DivStateStorageTest {
    private val permanentStateStorage = PermanentStateStorage()
    private val cardData = data(text(text = "Card"))
    private val rootPath = DivStatePath.fromState(0L)
    private val rootStates = listOf(
        DivData.State(div = text(text = "Root 0"), stateId = 0),
        DivData.State(div = text(text = "Root 1"), stateId = 1),
    )
    private val storage = newStorage()

    @Test
    fun `setActiveState invokes a bound variable setter`() {
        val received = mutableListOf<String>()
        storage.bindStateIdVariable(rootPath, "menu") { received.add(it) }

        storage.setActiveState(DivStatePath.parse("0/menu/main"))

        assertEquals(listOf("main"), received)
    }

    @Test
    fun `setActiveState does not touch unbound paths`() {
        val received = mutableListOf<String>()
        storage.bindStateIdVariable(rootPath, "menu") { received.add(it) }

        storage.setActiveState(DivStatePath.parse("0/footer/compact"))

        assertEquals(emptyList(), received)
    }

    @Test
    fun `unbindStateIdVariable stops sync`() {
        val received = mutableListOf<String>()
        storage.bindStateIdVariable(rootPath, "menu") { received.add(it) }
        storage.unbindStateIdVariable(rootPath, "menu")

        storage.setActiveState(DivStatePath.parse("0/menu/main"))

        assertEquals(emptyList(), received)
    }

    @Test
    fun `getActiveState returns the stored state id`() {
        storage.setActiveState(DivStatePath.parse("0/menu/main"))

        assertEquals("main", storage.getActiveState(rootPath, "menu"))
    }

    @Test
    fun `setActiveState switches only the last state of a nested path`() {
        storage.setActiveState(DivStatePath.parse("0/menu/main/details/expanded"))

        assertNull(storage.getActiveState(rootPath, "menu"))
        assertEquals(
            "expanded",
            storage.getActiveState(rootPath.append("menu", "main", "main"), "details"),
        )
    }

    @Test
    fun `tooltips with a slash in their ids keep their states apart`() {
        val path = DivStatePath.parse("0/child/open").withNamespace(tooltipStateNamespace("a/0/menu"))

        storage.setActiveState(path, target = null)

        val otherTooltipPath = DivStatePath.parse("0/menu/0").withNamespace(tooltipStateNamespace("a"))
        assertNull(storage.getActiveState(otherTooltipPath, "child"))
        assertEquals("open", storage.getActiveState(path.parentState(), "child"))
    }

    @Test
    fun `permanent state is available to a new storage of the same card`() {
        storage.setActiveState(DivStatePath.parse("0/menu/main"), temporary = false)

        assertEquals("main", newStorage().getPermanentState(rootPath, "menu"))
    }

    @Test
    fun `temporary state is not available to a new storage of the same card`() {
        storage.setActiveState(DivStatePath.parse("0/menu/main"))

        assertNull(newStorage().getPermanentState(rootPath, "menu"))
    }

    @Test
    fun `permanent state is not available to an existing storage of the same card`() {
        val existingStorage = newStorage()

        storage.setActiveState(DivStatePath.parse("0/menu/main"), temporary = false)

        assertNull(existingStorage.getPermanentState(rootPath, "menu"))
    }

    @Test
    fun `permanent state is not available to a storage of another data with the same log id`() {
        storage.setActiveState(DivStatePath.parse("0/menu/main"), temporary = false)

        val otherData = data(text(text = "Card"))
        assertEquals(cardData.logId, otherData.logId)
        assertNull(newStorage(otherData).getPermanentState(rootPath, "menu"))
    }

    @Test
    fun `permanent state of a tooltip is stored with its namespace`() {
        val path = DivStatePath.parse("0/child/open").withNamespace(tooltipStateNamespace("hint"))

        storage.setActiveState(path, target = null, temporary = false)

        val newStorage = newStorage()
        assertEquals("open", newStorage.getPermanentState(path.parentState(), "child"))
        assertNull(newStorage.getPermanentState(rootPath, "child"))
    }

    @Test
    fun `state that the element does not declare does not replace its permanent state`() {
        val target = DivStateTarget(menu(), mockLocalComponent())
        storage.setActiveState(DivStatePath.parse("0/menu/second"), target, temporary = false)

        storage.setActiveState(DivStatePath.parse("0/menu/removed"), target, temporary = false)

        assertEquals("second", newStorage().getPermanentState(rootPath, "menu"))
    }

    @Test
    fun `permanent state is stored only for the last state of a nested path`() {
        storage.setActiveState(DivStatePath.parse("0/menu/main/footer/compact"), temporary = false)

        val newStorage = newStorage()
        assertNull(newStorage.getPermanentState(rootPath, "menu"))
        val parentPath = DivStatePath.parse("0/menu/main")
        assertEquals("compact", newStorage.getPermanentState(parentPath, "footer"))
    }

    @Test
    fun `permanent state of a bound variable is stored`() {
        storage.bindStateIdVariable(rootPath, "menu") { /* */ }

        storage.setActiveState(DivStatePath.parse("0/menu/main"), temporary = false)

        assertEquals("main", newStorage().getPermanentState(rootPath, "menu"))
    }

    @Test
    fun `permanent state of a variable that is not bound yet is stored`() {
        val variableController = DivVariableController()
        variableController.declare(Variable.StringVariable("menu_state", "first"))
        val target = DivStateTarget(
            menu(stateIdVariable = "menu_state"),
            mockLocalComponent(variableController = variableController),
        )

        storage.setActiveState(DivStatePath.parse("0/menu/second"), target, temporary = false)

        assertEquals("second", newStorage().getPermanentState(rootPath, "menu"))
    }

    @Test
    fun `permanent state is not stored when the variable cannot be set`() {
        val component = mockLocalComponent(reporter = TestReporter().apply { failOnError = false })
        val target = DivStateTarget(menu(stateIdVariable = "unknown"), component)

        storage.setActiveState(DivStatePath.parse("0/menu/second"), target, temporary = false)

        assertNull(newStorage().getPermanentState(rootPath, "menu"))
    }

    @Test
    fun `permanent state is handed over to a bound variable`() {
        storage.setActiveState(DivStatePath.parse("0/menu/main"), temporary = false)
        val newStorage = newStorage()
        val received = mutableListOf<String>()

        newStorage.bindStateIdVariable(rootPath, "menu", permanentStateId = "main") { received.add(it) }

        assertEquals(listOf("main"), received)
        assertNull(newStorage.getPermanentState(rootPath, "menu"))
    }

    @Test
    fun `permanent state is handed over to a bound variable once`() {
        storage.setActiveState(DivStatePath.parse("0/menu/main"), temporary = false)
        val newStorage = newStorage()
        val received = mutableListOf<String>()
        newStorage.bindStateIdVariable(rootPath, "menu", permanentStateId = "main") { received.add(it) }
        newStorage.unbindStateIdVariable(rootPath, "menu")

        newStorage.bindStateIdVariable(rootPath, "menu", permanentStateId = "main") { received.add(it) }

        assertEquals(listOf("main"), received)
    }

    @Test
    fun `bound variable gets nothing when there is no permanent state`() {
        val received = mutableListOf<String>()

        newStorage().bindStateIdVariable(rootPath, "menu", permanentStateId = "main") { received.add(it) }

        assertEquals(emptyList(), received)
    }

    @Test
    fun `pending state has priority over permanent state when a variable is bound`() {
        storage.setActiveState(DivStatePath.parse("0/menu/main"), temporary = false)
        val newStorage = newStorage()
        newStorage.setActiveState(DivStatePath.parse("0/menu/details"))
        val received = mutableListOf<String>()

        newStorage.bindStateIdVariable(rootPath, "menu", permanentStateId = "main") { received.add(it) }

        assertEquals(listOf("details"), received)
    }

    @Test
    fun `state selected for a variable that is not bound yet replaces the restored permanent state`() {
        storage.setActiveState(DivStatePath.parse("0/menu/second"), temporary = false)
        val newStorage = newStorage()
        val variableController = DivVariableController()
        variableController.declare(Variable.StringVariable("menu_state", "first"))
        val target = DivStateTarget(
            menu(stateIdVariable = "menu_state"),
            mockLocalComponent(variableController = variableController),
        )

        newStorage.setActiveState(DivStatePath.parse("0/menu/first"), target)

        assertNull(newStorage.getPermanentState(rootPath, "menu"))
    }

    @Test
    fun `permanent root state is active in a new storage of the same card`() {
        storage.setActiveState(DivStatePath.parse("1"), temporary = false)

        assertEquals(1L, newStorage().getActiveRootState(rootStates)?.stateId)
    }

    @Test
    fun `temporary root state is not active in a new storage of the same card`() {
        storage.setActiveState(DivStatePath.parse("1"))

        assertEquals(0L, newStorage().getActiveRootState(rootStates)?.stateId)
    }

    @Test
    fun `permanent root state is not active in a storage of another data with the same log id`() {
        storage.setActiveState(DivStatePath.parse("1"), temporary = false)

        val otherData = data(text(text = "Card"))
        assertEquals(0L, newStorage(otherData).getActiveRootState(rootStates)?.stateId)
    }

    @Test
    fun `temporary root state has priority over permanent one`() {
        storage.setActiveState(DivStatePath.parse("1"), temporary = false)

        storage.setActiveState(DivStatePath.parse("0"))

        assertEquals(0L, storage.getActiveRootState(rootStates)?.stateId)
    }

    @Test
    fun `permanent nested state does not make a temporary root state permanent`() {
        storage.setActiveState(DivStatePath.parse("1"), temporary = false)
        storage.setActiveState(DivStatePath.parse("0"))

        storage.setActiveState(DivStatePath.parse("0/menu/main"), temporary = false)

        assertEquals(1L, newStorage().getActiveRootState(rootStates)?.stateId)
    }

    @Test
    fun `permanent nested state does not make the initial root state permanent`() {
        storage.setActiveState(DivStatePath.parse("0/menu/main"), temporary = false)

        val reorderedRootStates = listOf(rootStates[1], rootStates[0])
        assertEquals(1L, newStorage().getActiveRootState(reorderedRootStates)?.stateId)
    }

    @Test
    fun `permanent root state that is not declared falls back to the first state`() {
        storage.setActiveState(DivStatePath.parse("1"), temporary = false)

        val remainingRootStates = listOf(rootStates[0])
        assertEquals(0L, newStorage().getActiveRootState(remainingRootStates)?.stateId)
    }

    @Test
    fun `swipe dismissal is isolated for different composition keys`() {
        val state = state(
            stateId = "main",
            swipeOutActions = listOf(action(url = "divkit-test://swipe")),
        )
        val first = storage.getSwipeOutState(1L, state)
        first?.value = true

        val second = storage.getSwipeOutState(2L, state)

        assertEquals(false, second?.value)
    }

    @Test
    fun `clear resets swipe dismissal`() {
        val state = state(
            stateId = "main",
            swipeOutActions = listOf(action(url = "divkit-test://swipe")),
        )
        storage.getSwipeOutState(1L, state)?.value = true

        storage.clear()

        assertEquals(false, storage.getSwipeOutState(1L, state)?.value)
    }

    @Test
    fun `clear wipes states and bindings`() {
        storage.setActiveState(DivStatePath.parse("0/menu/main"))
        storage.bindStateIdVariable(rootPath, "menu") { /* */ }

        storage.clear()

        assertNull(storage.getActiveState(rootPath, "menu"))
        storage.setActiveState(DivStatePath.parse("0/menu/details"))
        assertEquals("details", storage.getActiveState(rootPath, "menu"))
    }

    private fun newStorage(data: DivData = cardData) = createStateStorage(
        data = data,
        permanentStateStorage = permanentStateStorage,
        rootStates = rootStates,
    )

    private fun menu(stateIdVariable: String? = null) = state(
        id = "menu",
        stateIdVariable = stateIdVariable,
        states = listOf(state(stateId = "first"), state(stateId = "second")),
    ).value
}
