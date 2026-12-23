package com.yandex.div.compose.state

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.createStateStorage
import com.yandex.div.compose.tooltips.tooltipStateNamespace
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.DivData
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
    private val cardData = data(text(text = "Card"))
    private val rootPath = DivStatePath.fromState(0L)
    private val rootStates = listOf(
        DivData.State(div = text(text = "Root 0"), stateId = 0),
        DivData.State(div = text(text = "Root 1"), stateId = 1),
    )
    private val storage = createStateStorage(cardData)

    @Test
    fun `setActiveState invokes a bound variable setter`() {
        val received = mutableListOf<String>()
        storage.bindStateIdVariable(rootPath, "menu") { received.add(it) }

        storage.setActiveState(DivStatePath.parse("0/menu/main"))

        assertEquals(listOf("main"), received)
    }

    @Test
    fun `binding a variable delivers a pending state only once`() {
        val received = mutableListOf<String>()
        storage.setActiveState(DivStatePath.parse("0/menu/main"))

        storage.bindStateIdVariable(rootPath, "menu") { received.add(it) }
        storage.unbindStateIdVariable(rootPath, "menu")
        storage.bindStateIdVariable(rootPath, "menu") { received.add(it) }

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
    fun `temporary state is not available to a new storage of the same card`() {
        storage.setActiveState(DivStatePath.parse("0/menu/main"))

        assertNull(createStateStorage(cardData).getActiveState(rootPath, "menu"))
    }

    @Test
    fun `temporary root state is not active in a new storage of the same card`() {
        storage.setActiveState(DivStatePath.parse("1"))

        assertEquals(0L, createStateStorage(cardData).getActiveRootState(rootStates)?.stateId)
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
}
