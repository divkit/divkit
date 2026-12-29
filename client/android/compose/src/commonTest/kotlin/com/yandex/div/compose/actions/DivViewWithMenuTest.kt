package com.yandex.div.compose.actions

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivAlignmentHorizontal
import com.yandex.div.model.DivAlignmentVertical
import com.yandex.div.model.DivContainer
import com.yandex.div.test.model.action
import com.yandex.div.test.model.container
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.menuItem
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivViewWithMenuTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val reporter = TestReporter()

    private val configuration = divConfiguration {
        actionHandler = this@DivViewWithMenuTest.actionHandler
        reporter = this@DivViewWithMenuTest.reporter
    }

    @Test
    fun `menu appears when element with menu action is clicked`() = runComposeUiTest {
        setCardContent(
            menuItem(
                action = action(),
                text = "Item 1"
            ),
            menuItem(
                action = action(),
                text = "Item 2"
            )
        )

        onNodeWithText("Item 1").assertDoesNotExist()
        onNodeWithText("Item 2").assertDoesNotExist()

        onNodeWithText("button").performClick()

        onNodeWithText("Item 1").assertIsDisplayed()
        onNodeWithText("Item 2").assertIsDisplayed()
    }

    @Test
    fun `menu anchor stays in place when menu is opened in overlap container`() = runComposeUiTest {
        setCardContent(
            container(
                height = fixed(100),
                items = listOf(
                    container(
                        action = action(
                            menuItems = listOf(
                                menuItem(
                                    action = action(),
                                    text = "Details"
                                )
                            )
                        ),
                        alignmentHorizontal = DivAlignmentHorizontal.RIGHT,
                        alignmentVertical = DivAlignmentVertical.TOP,
                        height = fixed(40),
                        items = listOf(text(text = "Menu")),
                        orientation = DivContainer.Orientation.OVERLAP,
                        width = fixed(40)
                    )
                ),
                orientation = DivContainer.Orientation.OVERLAP
            )
        )
        val menuButton = onNodeWithText("Menu")
        val initialBounds = menuButton.fetchSemanticsNode().boundsInRoot
        val rootBounds = onRoot().fetchSemanticsNode().boundsInRoot

        assertEquals(rootBounds.right, initialBounds.right)
        assertEquals(rootBounds.top, initialBounds.top)

        menuButton.performClick()

        onNodeWithText("Details").assertIsDisplayed()
        assertEquals(initialBounds, menuButton.fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun `menu appears for element with long tap action`() = runComposeUiTest {
        setCardContent(
            text(
                longTapActions = listOf(
                    action(
                        menuItems = listOf(
                            menuItem(
                                action = action(),
                                text = "Menu Item"
                            )
                        )
                    )
                ),
                text = "button"
            )
        )

        onNodeWithText("button").performClick()

        onNodeWithText("Menu Item").assertDoesNotExist()

        onNodeWithText("button").performTouchInput { longClick() }

        onNodeWithText("Menu Item").assertIsDisplayed()
    }

    @Test
    fun `menu appears for element with double tap action`() = runComposeUiTest {
        setCardContent(
            text(
                doubleTapActions = listOf(
                    action(
                        menuItems = listOf(
                            menuItem(
                                action = action(),
                                text = "Menu Item"
                            )
                        )
                    )
                ),
                text = "button"
            )
        )

        onNodeWithText("button").performClick()

        onNodeWithText("Menu Item").assertDoesNotExist()

        onNodeWithText("button").performTouchInput {
            advanceEventTime(viewConfiguration.doubleTapTimeoutMillis)
            doubleClick()
        }
        waitForIdle()

        onNodeWithText("Menu Item").assertIsDisplayed()
    }

    @Test
    fun `menu item with disabled actions is ignored`() = runComposeUiTest {
        setCardContent(
            menuItem(
                action = action(),
                text = "Enabled Item"
            ),
            menuItem(
                action = action(isEnabled = false),
                text = "Disabled Item"
            )
        )

        onNodeWithText("button").performClick()

        onNodeWithText("Enabled Item").assertIsDisplayed()
        onNodeWithText("Disabled Item").assertDoesNotExist()
    }

    @Test
    fun `action is triggered when menu item is clicked`() = runComposeUiTest {
        setCardContent(
            menuItem(
                action = action(id = "menu_item"),
                text = "Menu Item"
            )
        )

        onNodeWithText("button").performClick()
        actionHandler.reset()

        onNodeWithText("Menu Item").assertIsDisplayed()
        onNodeWithText("Menu Item").performClick()
        onNodeWithText("Menu Item").assertDoesNotExist()

        assertEquals(actionData(id = "menu_item"), actionHandler.handledAction)
    }

    @Test
    fun `menu appears and action is handled for an action that contains both menuItems and url`() = runComposeUiTest {
        setCardContent(
            text(
                action = action(
                    id = "action_with_menu",
                    menuItems = listOf(
                        menuItem(
                            action = action(),
                            text = "Menu Item"
                        )
                    ),
                    url = "custom://url"
                ),
                text = "button"
            )
        )

        onNodeWithText("button").performClick()

        onNodeWithText("Menu Item").assertIsDisplayed()

        assertEquals(
            actionData(id = "action_with_menu", url = "custom://url"),
            actionHandler.handledAction
        )
    }

    private fun ComposeUiTest.setCardContent(vararg menuItems: DivAction.MenuItem) {
        setCardContent(
            text(
                action = action(menuItems = menuItems.toList()),
                text = "button"
            )
        )
    }

    private fun ComposeUiTest.setCardContent(content: Div) {
        setDivContent(configuration, content)
    }
}
