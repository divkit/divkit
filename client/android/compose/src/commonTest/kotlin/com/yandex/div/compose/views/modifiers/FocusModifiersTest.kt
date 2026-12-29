package com.yandex.div.compose.views.modifiers

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivFocus
import com.yandex.div.model.DivInput
import com.yandex.div.model.DivPatch
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.input
import com.yandex.div.test.model.text
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class FocusModifiersTest : ComposeTestBase() {
    private val variables = DivVariableController()

    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = variables
    }

    private lateinit var focusManager: FocusManager

    @Test
    fun `forward id overrides default tab order`() = runComposeUiTest {
        setFocusContent(DivFocus.NextFocusIds(forward = constant("target")))
        onNodeWithTag("source").performSemanticsAction(SemanticsActions.RequestFocus)

        onNodeWithTag("source").performKeyInput { pressKey(Key.Tab) }

        onNodeWithTag("target").assertIsFocused()
    }

    @Test
    fun `up id overrides spatial navigation`() = runComposeUiTest {
        setFocusContent(DivFocus.NextFocusIds(up = constant("target")))
        onNodeWithTag("source").performSemanticsAction(SemanticsActions.RequestFocus)

        runOnIdle { focusManager.moveFocus(FocusDirection.Up) }

        onNodeWithTag("target").assertIsFocused()
    }

    @Test
    fun `down id overrides spatial navigation`() = runComposeUiTest {
        setFocusContent(DivFocus.NextFocusIds(down = constant("target")))
        onNodeWithTag("source").performSemanticsAction(SemanticsActions.RequestFocus)

        runOnIdle { focusManager.moveFocus(FocusDirection.Down) }

        onNodeWithTag("target").assertIsFocused()
    }

    @Test
    fun `left id handles physical left in rtl`() = runComposeUiTest {
        setFocusContent(DivFocus.NextFocusIds(left = constant("target")), LayoutDirection.Rtl)
        onNodeWithTag("source").performSemanticsAction(SemanticsActions.RequestFocus)

        runOnIdle { focusManager.moveFocus(FocusDirection.Left) }

        onNodeWithTag("target").assertIsFocused()
    }

    @Test
    fun `right id handles physical right in rtl`() = runComposeUiTest {
        setFocusContent(DivFocus.NextFocusIds(right = constant("target")), LayoutDirection.Rtl)
        onNodeWithTag("source").performSemanticsAction(SemanticsActions.RequestFocus)

        runOnIdle { focusManager.moveFocus(FocusDirection.Right) }

        onNodeWithTag("target").assertIsFocused()
    }

    @Test
    fun `tab keeps default order when forward id is absent`() = runComposeUiTest {
        setFocusContent(DivFocus.NextFocusIds(right = constant("target")))
        onNodeWithTag("source").performSemanticsAction(SemanticsActions.RequestFocus)

        onNodeWithTag("source").performKeyInput { pressKey(Key.Tab) }

        onNodeWithTag("default").assertIsFocused()
    }

    @Test
    fun `forward id moves focus from text to input`() = runComposeUiTest {
        variables.declare(Variable.StringVariable("input", ""))
        setDivContent(
            configuration = configuration,
            data = data(container(items = listOf(
                text(
                    id = "source",
                    text = "Source",
                    focus = DivFocus(nextFocusIds = DivFocus.NextFocusIds(forward = constant("target"))),
                ),
                text(id = "default", text = "Default", focus = DivFocus()),
                input(id = "target", textVariable = "input"),
            ))),
        )
        onNodeWithTag("source").performSemanticsAction(SemanticsActions.RequestFocus)

        onNodeWithTag("source").performKeyInput { pressKey(Key.Tab) }

        onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun `forward id moves focus from input to text`() = runComposeUiTest {
        variables.declare(Variable.StringVariable("input", ""))
        setDivContent(
            configuration = configuration,
            data = data(container(items = listOf(
                input(
                    textVariable = "input",
                    keyboardType = constant(DivInput.KeyboardType.SINGLE_LINE_TEXT),
                    focus = DivFocus(nextFocusIds = DivFocus.NextFocusIds(forward = constant("target"))),
                ),
                text(id = "default", text = "Default", focus = DivFocus()),
                text(id = "target", text = "Target", focus = DivFocus()),
            ))),
        )
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)

        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Tab) }

        onNodeWithTag("target").assertIsFocused()
    }

    @Test
    fun `forward id observes expression changes`() = runComposeUiTest {
        val target = Variable.StringVariable("target_id", "default")
        variables.declare(target)
        setFocusContent(DivFocus.NextFocusIds(forward = expression("@{target_id}")))
        onNodeWithTag("source").performSemanticsAction(SemanticsActions.RequestFocus)
        runOnIdle { target.set("target") }
        waitForIdle()

        onNodeWithTag("source").performKeyInput { pressKey(Key.Tab) }

        onNodeWithTag("target").assertIsFocused()
    }

    @Test
    fun `forward id uses replacement target after patch`() = runComposeUiTest {
        variables.declare(Variable.StringVariable("input", ""))
        val divContext = createDivContext(configuration)
        val card = data(container(items = listOf(
            text(
                id = "source",
                text = "Source",
                focus = DivFocus(nextFocusIds = DivFocus.NextFocusIds(forward = constant("target"))),
            ),
            text(id = "default", text = "Default", focus = DivFocus()),
            text(id = "target", text = "Target", focus = DivFocus()),
        )))
        setDivContent(divContext, card)
        onNodeWithTag("source").performSemanticsAction(SemanticsActions.RequestFocus)
        runOnIdle {
            runBlocking {
                assertTrue(divContext.patcher.applyPatch(card, DivPatch(listOf(
                    DivPatch.Change("target", listOf(input(id = "target", textVariable = "input"))),
                ))))
            }
        }
        waitForIdle()

        onNodeWithTag("source").performKeyInput { pressKey(Key.Tab) }

        onNode(hasSetTextAction()).assertIsFocused()
    }

    private fun ComposeUiTest.setFocusContent(
        nextFocusIds: DivFocus.NextFocusIds,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    ) {
        setContentWithDivContext(configuration) {
            focusManager = LocalFocusManager.current
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                DivView(data(container(items = listOf(
                    text(id = "source", text = "Source", focus = DivFocus(nextFocusIds = nextFocusIds)),
                    text(id = "default", text = "Default", focus = DivFocus()),
                    text(id = "target", text = "Target", focus = DivFocus()),
                ))))
            }
        }
    }
}
