package com.yandex.div.compose.views.container

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivBorder
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.border
import com.yandex.div.test.model.container
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.intExpression
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivContainerClippingTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val radius = Variable.IntegerVariable("radius", 16)
    private val clip = Variable.BooleanVariable("clip", true)

    private val configuration = divConfiguration {
        actionHandler = this@DivContainerClippingTest.actionHandler
        reporter = TestReporter()
        variableController = DivVariableController().apply { declare(radius, clip) }
    }

    @Test
    fun `rounded container rejects clicks on overflowing child`() = runComposeUiTest {
        setContainerContent(border(cornerRadius = 16))

        clickAt(150f, 50f)

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `rounded container accepts clicks on visible child`() = runComposeUiTest {
        setContainerContent(border(cornerRadius = 16))

        clickAt(50f, 50f)

        assertEquals(listOf(actionData(id = "child")), actionHandler.handledActions)
    }

    @Test
    fun `child semantics bounds remain clipped by rounded container`() = runComposeUiTest {
        setContainerContent(border(cornerRadius = 16))

        val parentBounds = onNodeWithTag("parent").fetchSemanticsNode().boundsInRoot
        val childBounds = onNodeWithTag("child").fetchSemanticsNode().boundsInRoot

        assertEquals(parentBounds, childBounds)
    }

    @Test
    fun `zero radius expression keeps overflowing child unclickable`() = runComposeUiTest {
        setContainerContent(border(cornerRadius = intExpression("@{radius}")))

        radius.set(0)
        waitForIdle()
        clickAt(150f, 50f)

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `disabling rectangular bounds clipping makes overflowing child clickable`() =
        runComposeUiTest {
            setContainerContent(border())

            clip.set(false)
            waitForIdle()
            clickAt(150f, 50f)

            assertEquals(listOf(actionData(id = "child")), actionHandler.handledActions)
        }

    private fun ComposeUiTest.setContainerContent(border: DivBorder) {
        setDivContent(
            configuration = configuration,
            content = container(
                id = "root",
                width = fixed(300),
                height = fixed(200),
                items = listOf(
                    container(
                        id = "parent",
                        width = fixed(100),
                        height = fixed(100),
                        border = border,
                        clipToBounds = booleanExpression("@{clip}"),
                        items = listOf(
                            container(
                                id = "child",
                                width = fixed(200),
                                height = fixed(100),
                                action = action(id = "child"),
                            )
                        ),
                    )
                ),
            )
        )
    }

    private fun ComposeUiTest.clickAt(x: Float, y: Float) {
        onNodeWithTag("root").performTouchInput {
            click(Offset(x * width / 300f, y * height / 200f))
        }
    }
}
