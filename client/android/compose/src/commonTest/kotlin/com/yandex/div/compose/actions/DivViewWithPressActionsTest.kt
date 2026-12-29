package com.yandex.div.compose.actions

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.actionData
import com.yandex.div.compose.cancelTouch
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivFocus
import com.yandex.div.model.DivGallery
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivViewWithPressActionsTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()

    private val handledActions: List<DivActionData>
        get() = actionHandler.handledActions

    private val configuration = divConfiguration {
        actionHandler = this@DivViewWithPressActionsTest.actionHandler
    }

    @Test
    fun `pressStartActions run on down`() = runComposeUiTest {
        setCardContent(
            text(
                id = "button",
                text = constant("Button"),
                pressStartActions = listOf(action(url = "test://start")),
            )
        )

        pressButton()

        assertEquals(
            listOf(actionData(source = DivActionSource.GESTURE, url = "test://start")),
            handledActions
        )
    }

    @Test
    fun `pressEndActions run on up`() = runComposeUiTest {
        setCardContent(
            text(
                id = "button",
                text = constant("Button"),
                pressEndActions = listOf(action(url = "test://end"))
            )
        )

        pressButton()
        releaseButton()

        assertEquals(
            listOf(actionData(source = DivActionSource.GESTURE, url = "test://end")),
            handledActions
        )
    }

    @Test
    fun `pressEndActions run on cancel`() = runComposeUiTest {
        setCardContent(
            text(
                id = "button",
                text = constant("Button"),
                pressStartActions = listOf(action(url = "test://start")),
                pressEndActions = listOf(action(url = "test://end"))
            )
        )

        val button = onNodeWithTag("button")
        button.performTouchInput { down(center) }
        cancelTouch(button)
        waitForIdle()

        assertEquals(
            listOf(
                actionData(source = DivActionSource.GESTURE, url = "test://start"),
                actionData(source = DivActionSource.GESTURE, url = "test://end"),
            ),
            handledActions
        )
    }

    @Test
    fun `pressEndActions restore text after press recomposition`() = runComposeUiTest {
        setCardContent(
            text(
                id = "button",
                text = expression("@{is_pressed ? 'Pressed' : 'Not pressed'}"),
                variables = listOf(variable("is_pressed", false)),
                pressStartActions = listOf(
                    action(url = "div-action://set_variable?name=is_pressed&value=true")
                ),
                pressEndActions = listOf(
                    action(url = "div-action://set_variable?name=is_pressed&value=false")
                )
            )
        )

        pressButton()
        onNodeWithTag("button").assertTextEquals("Pressed")
        releaseButton()
        onNodeWithTag("button").assertTextEquals("Not pressed")
    }

    @Test
    fun `press actions run before tap actions`() = runComposeUiTest {
        setCardContent(
            button(action = action(url = "test://tap")),
        )

        onNodeWithTag("button").performTouchInput { click() }

        assertEquals(
            listOf(
                actionData(source = DivActionSource.GESTURE, url = "test://start"),
                actionData(source = DivActionSource.GESTURE, url = "test://end"),
                actionData(url = "test://tap"),
            ),
            handledActions
        )
    }

    @Test
    fun `element with press actions has no accessibility click`() = runComposeUiTest {
        setCardContent(
            button()
        )

        onNodeWithTag("button").assertHasNoClickAction()
    }

    @Test
    fun `press actions blocks parent tap actions`() = runComposeUiTest {
        setCardContent(
            container(
                action = action(url = "test://parent"),
                items = listOf(button()),
            )
        )

        pressButton()
        releaseButton()

        assertEquals(
            listOf(
                actionData(source = DivActionSource.GESTURE, url = "test://start"),
                actionData(source = DivActionSource.GESTURE, url = "test://end"),
            ),
            handledActions
        )
    }

    @Test
    fun `pressStartActions are handled for element in gallery`() = runComposeUiTest {
        setCardContent(
            gallery(
                height = fixed(50),
                orientation = constant(DivGallery.Orientation.VERTICAL),
                items = listOf(button(height = 200))
            )
        )

        onNodeWithTag("button").performTouchInput {
            down(Offset(20f, 20f))
        }

        assertEquals(
            listOf(actionData(source = DivActionSource.GESTURE, url = "test://start")),
            handledActions
        )
    }

    @Test
    fun `longTapActions run with press actions`() = runComposeUiTest {
        setCardContent(
            button(longTapActions = listOf(action(url = "test://long")))
        )

        onNodeWithTag("button").performTouchInput {
            down(center)
            advanceEventTime(1000)
            up()
        }
        waitForIdle()

        assertEquals(
            listOf(
                actionData(source = DivActionSource.GESTURE, url = "test://start"),
                actionData(source = DivActionSource.LONG_TAP, url = "test://long"),
                actionData(source = DivActionSource.GESTURE, url = "test://end"),
            ),
            handledActions
        )
    }

    @Test
    fun `doubleTapActions run after second press end`() = runComposeUiTest {
        setCardContent(
            button(doubleTapActions = listOf(action(url = "test://double_tap")))
        )

        onNodeWithTag("button").performTouchInput { doubleClick() }

        assertEquals(
            listOf(
                actionData(source = DivActionSource.GESTURE, url = "test://start"),
                actionData(source = DivActionSource.GESTURE, url = "test://end"),
                actionData(source = DivActionSource.GESTURE, url = "test://start"),
                actionData(source = DivActionSource.GESTURE, url = "test://end"),
                actionData(source = DivActionSource.DOUBLE_TAP, url = "test://double_tap"),
            ),
            handledActions
        )
    }

    @Test
    fun `accessibility click runs tap actions without touch press actions`() = runComposeUiTest {
        setCardContent(
            button(action = action(url = "test://tap"))
        )

        onNodeWithTag("button").performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(
            listOf(actionData(url = "test://tap")),
            handledActions
        )
    }

    @Test
    fun `keyboard enter runs tap actions without touch press actions`() = runComposeUiTest {
        setCardContent(
            button(action = action(url = "test://tap"), focus = DivFocus())
        )

        onNodeWithTag("button").performSemanticsAction(SemanticsActions.RequestFocus)
        onNodeWithTag("button").performKeyInput { pressKey(Key.Enter) }

        assertEquals(
            listOf(actionData(url = "test://tap")),
            handledActions
        )
    }

    @Test
    fun `element with press actions captures focus`() = runComposeUiTest {
        setCardContent(button(focus = DivFocus()))

        pressButton()

        onNodeWithTag("button").assertIsFocused()
    }

    private fun button(
        action: DivAction? = null,
        doubleTapActions: List<DivAction>? = null,
        longTapActions: List<DivAction>? = null,
        height: Int = 40,
        focus: DivFocus? = null,
    ): Div = text(
        id = "button",
        text = constant("Button"),
        height = fixed(height),
        focus = focus,
        action = action,
        doubleTapActions = doubleTapActions,
        longTapActions = longTapActions,
        pressStartActions = listOf(action(url = "test://start")),
        pressEndActions = listOf(action(url = "test://end"))
    )

    private fun ComposeUiTest.setCardContent(content: Div) {
        setDivContent(configuration, content)
    }

    private fun ComposeUiTest.pressButton() {
        onNodeWithTag("button").performTouchInput { down(center) }
    }

    private fun ComposeUiTest.releaseButton() {
        onNodeWithTag("button").performTouchInput { up() }
    }
}
