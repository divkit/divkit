package com.yandex.div.compose

import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.model.Div
import com.yandex.div.test.model.action
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.input
import com.yandex.div.test.model.insets
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@RunWith(AndroidJUnit4::class)
class DivViewInputFocusTapTest {
    @get:Rule
    val rule = createComposeRule()

    private val actions = TestExternalActionHandler()

    // The paddings are wider than the touch target of the text field.
    private val paddedInput = input(id = "input", textVariable = "input", paddings = insets(40))
    private val label = text(id = "label", text = "Label")

    @Test
    fun `tap on an element without actions clears the input focus`() {
        setContentWithFocusedInput(container(items = listOf(paddedInput, label)))

        rule.onNodeWithTag("label").performTouchInput { click() }

        inputNode().assertIsNotFocused()
    }

    @Test
    fun `swipe over an element without actions keeps the input focus`() {
        setContentWithFocusedInput(container(items = listOf(paddedInput, label)))

        rule.onNodeWithTag("label").performTouchInput {
            down(center)
            moveBy(Offset(viewConfiguration.touchSlop * 2, 0f))
            up()
        }

        inputNode().assertIsFocused()
    }

    @Test
    fun `tap on the padding of a focused input keeps its focus`() {
        setContentWithFocusedInput(container(items = listOf(paddedInput, label)))

        tapInputPadding()

        inputNode().assertIsFocused()
    }

    @Test
    fun `tap on the padding of a focused input starts the action of its container`() {
        setContentWithFocusedInput(
            container(action = action(url = "test://container"), items = listOf(paddedInput))
        )

        tapInputPadding()

        assertEquals(listOf(actionData(url = "test://container")), actions.handledActions)
        inputNode().assertIsFocused()
    }

    @Test
    fun `touch on an element without actions is left to the host while no input has focus`() {
        setContent(container(items = listOf(paddedInput, label)))
        val node = rule.onNodeWithTag("label").fetchSemanticsNode()
        val view = (node.root as ViewRootForTest).view
        val position = node.boundsInRoot.center
        val down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, position.x, position.y, 0)
        down.source = InputDevice.SOURCE_TOUCHSCREEN

        // A view that does not handle the touch leaves it to its parent: the host of the card.
        val isHandled = rule.runOnIdle { view.dispatchTouchEvent(down) }
        down.recycle()

        assertFalse(isHandled)
    }

    private fun setContent(content: Div) {
        val card = data(content, variables = listOf(variable("input", "Text")))
        rule.setContentWithDivContext(divConfiguration { actionHandler = actions }) { DivView(card) }
    }

    private fun setContentWithFocusedInput(content: Div) {
        setContent(content)
        inputNode().performTouchInput { click() }
        inputNode().assertIsFocused()
    }

    private fun tapInputPadding() {
        rule.onNodeWithTag("input", useUnmergedTree = true)
            .performTouchInput { click(Offset(centerX, 2f)) }
    }

    // A container with actions merges the semantics of its items, hence the unmerged tree.
    private fun inputNode() = rule.onNode(
        hasSetTextAction() and hasAnyAncestor(hasTestTag("input")),
        useUnmergedTree = true,
    )
}
