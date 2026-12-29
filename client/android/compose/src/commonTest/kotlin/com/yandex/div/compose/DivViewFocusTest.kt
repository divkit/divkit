package com.yandex.div.compose

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.SubcomposeLayoutState
import androidx.compose.ui.layout.SubcomposeSlotReusePolicy
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.model.Div
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivFocus
import com.yandex.div.model.DivVisibility
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.accessibility
import com.yandex.div.test.model.action
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.input
import com.yandex.div.test.model.slider
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.visibilityExpression
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivViewFocusTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val visibility = Variable.StringVariable("visibility", "visible")
    private val enabled = Variable.BooleanVariable("enabled", true)
    private val captureFocus = Variable.BooleanVariable("capture_focus", true)
    private val reporter = TestReporter()

    private val variables = DivVariableController().apply {
        declare(visibility, enabled, captureFocus, Variable.StringVariable("input", ""))
    }

    private val configuration = divConfiguration {
        actionHandler = this@DivViewFocusTest.actionHandler
        reporter = this@DivViewFocusTest.reporter
        variableController = variables
    }

    // Keep taps on the slider outside the input's minimum touch target.
    private val inputSpacer = text(text = "", height = fixed(48))

    private val focus = DivFocus(
        onFocus = listOf(action(id = "focus")),
        onBlur = listOf(action(id = "blur")),
    )

    @Test
    fun `initial unfocused state does not dispatch blur`() = runComposeUiTest {
        setCardContent(
            text(id = "text", text = "Text", focus = focus)
        )

        waitForIdle()

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `input focus dispatches focus action`() = runComposeUiTest {
        setCardContent(
            input(textVariable = "input", focus = focus)
        )

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)

        assertEquals(
            actionData(id = "focus", source = DivActionSource.FOCUS),
            actionHandler.handledAction
        )
    }

    @Test
    fun `slider focus dispatches focus action`() = runComposeUiTest {
        setCardContent(
            slider(id = "slider", focus = focus)
        )

        onNodeWithTag("slider").performSemanticsAction(SemanticsActions.RequestFocus)

        assertEquals(actionData(id = "focus", source = DivActionSource.FOCUS), actionHandler.handledAction)
    }

    @Test
    fun `merged slider retains focus semantics`() = runComposeUiTest {
        setCardContent(
            slider(
                id = "slider",
                focus = focus,
                accessibility = accessibility(mode = DivAccessibility.Mode.MERGE),
            )
        )

        onNodeWithTag("slider").performSemanticsAction(SemanticsActions.RequestFocus)

        onNodeWithTag("slider").assertIsFocused()

        assertEquals(
            listOf(actionData(id = "focus", source = DivActionSource.FOCUS)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `excluded slider has no focus semantics`() = runComposeUiTest {
        setCardContent(
            slider(
                id = "slider",
                focus = focus,
                accessibility = accessibility(mode = DivAccessibility.Mode.EXCLUDE),
            )
        )

        onNodeWithTag("slider")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.RequestFocus))

        onNodeWithTag("slider")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Focused))
    }

    @Test
    fun `touch transfers input focus to slider`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    input(textVariable = "input", focus = focus),
                    slider(id = "slider", focus = focus),
                )
            )
        )

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        onNodeWithTag("slider").performTouchInput { click() }

        onNodeWithTag("slider").assertIsFocused()

        assertEquals(
            listOf(
                actionData(id = "blur", source = DivActionSource.BLUR),
                actionData(id = "focus", source = DivActionSource.FOCUS),
            ),
            actionHandler.handledActions
        )
    }

    @Test
    fun `slider drag continues after gaining focus`() = runComposeUiTest {
        val value = Variable.IntegerVariable("value", 0)
        variables.declare(value)
        setCardContent(
            slider(
                id = "slider",
                focus = focus,
                thumbValueVariable = "value",
            )
        )
        val slider = onNodeWithTag("slider")

        slider.performTouchInput { down(centerLeft) }
        waitForIdle()
        slider.performTouchInput {
            moveTo(centerRight)
            up()
        }

        assertEquals(
            listOf(actionData(id = "focus", source = DivActionSource.FOCUS)),
            actionHandler.handledActions
        )

        assertEquals(100L, value.getValue())
    }

    @Test
    fun `touching slider without focus settings preserves input focus`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    input(textVariable = "input", focus = focus),
                    slider(id = "slider"),
                )
            )
        )
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        onNodeWithTag("slider").performTouchInput { click() }

        onNode(hasSetTextAction()).assertIsFocused()
        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `touching disabled slider clears input focus without focusing the slider`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    input(textVariable = "input", focus = focus),
                    inputSpacer,
                    slider(id = "slider", focus = focus, isEnabled = constant(false)),
                )
            )
        )
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        onNode(hasSetTextAction()).assertIsFocused()
        actionHandler.reset()

        onNodeWithTag("slider").performTouchInput { click() }

        // A disabled slider does not handle the tap, so it clears the input focus like a tap on
        // any element without actions.
        onNode(hasSetTextAction()).assertIsNotFocused()
        assertEquals(
            listOf(actionData(id = "blur", source = DivActionSource.BLUR)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `touch focuses reenabled slider`() = runComposeUiTest {
        enabled.set(false)
        setCardContent(
            slider(
                id = "slider",
                focus = focus,
                isEnabled = booleanExpression("@{enabled}"),
            )
        )
        enabled.set(true)

        onNodeWithTag("slider").performTouchInput { click() }

        onNodeWithTag("slider").assertIsFocused()

        assertEquals(
            listOf(actionData(id = "focus", source = DivActionSource.FOCUS)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `touching invisible slider area clears input focus`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    input(textVariable = "input", focus = focus),
                    inputSpacer,
                    container(
                        id = "slider_area",
                        items = listOf(
                            container(
                                visibility = constant(DivVisibility.INVISIBLE),
                                items = listOf(
                                    slider(
                                        focus = focus,
                                        pressStartActions = listOf(action(id = "slider_press")),
                                    ),
                                )
                            ),
                        )
                    ),
                )
            )
        )
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        onNode(hasSetTextAction()).assertIsFocused()
        actionHandler.reset()

        onNodeWithTag("slider_area").performTouchInput { click() }

        onNode(hasSetTextAction()).assertIsNotFocused()
        assertEquals(
            listOf(actionData(id = "blur", source = DivActionSource.BLUR)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `disabling slider clears focus`() = runComposeUiTest {
        setCardContent(
            slider(
                id = "slider",
                focus = focus,
                isEnabled = booleanExpression("@{enabled}"),
            )
        )
        onNodeWithTag("slider").performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        enabled.set(false)

        onNodeWithTag("slider").assert(isFocused().not())

        assertEquals(
            listOf(actionData(id = "blur", source = DivActionSource.BLUR)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `disabling action preserves element focus`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    text(id = "other", text = "Other", focus = DivFocus()),
                    text(
                        id = "text",
                        text = "Text",
                        focus = focus,
                        action = action(id = "tap").copy(isEnabled = booleanExpression("@{enabled}"))
                    ),
                )
            )
        )
        onNodeWithTag("text").performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        enabled.set(false)

        onNodeWithTag("text").assertIsFocused()
        onNodeWithTag("text").performKeyInput { pressKey(Key.Enter) }
        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `enabling action preserves element focus`() = runComposeUiTest {
        enabled.set(false)
        setCardContent(
            container(
                items = listOf(
                    text(id = "other", text = "Other", focus = DivFocus()),
                    text(
                        id = "text",
                        text = "Text",
                        focus = focus,
                        action = action(id = "tap").copy(isEnabled = booleanExpression("@{enabled}"))
                    ),
                )
            )
        )
        onNodeWithTag("text").performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        enabled.set(true)

        onNodeWithTag("text").assertIsFocused()

        assertEquals(emptyList(), actionHandler.handledActions)

        onNodeWithTag("text").performKeyInput { pressKey(Key.Enter) }

        assertEquals(
            listOf(actionData(id = "tap", source = DivActionSource.TAP)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `disabled action consumes tap without invoking parent action`() = runComposeUiTest {
        setCardContent(
            container(
                action = action(id = "parent"),
                items = listOf(
                    text(
                        id = "text",
                        text = "Text",
                        focus = DivFocus(),
                        action = action(id = "tap").copy(isEnabled = constant(false)),
                    )
                ),
            )
        )

        onNodeWithTag("text").assertHasClickAction().assertIsEnabled()
        onNodeWithTag("text").performTouchInput { click() }

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `requesting current focus does not repeat callbacks`() = runComposeUiTest {
        setCardContent(
            text(id = "text", text = "Text", focus = focus)
        )

        onNodeWithTag("text").performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        onNodeWithTag("text").performSemanticsAction(SemanticsActions.RequestFocus)

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `keyboard activates focused element action`() = runComposeUiTest {
        setCardContent(
            text(
                id = "text",
                text = "Text",
                focus = focus,
                action = action(id = "tap"),
            )
        )

        onNodeWithTag("text").performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        onNodeWithTag("text").performKeyInput { pressKey(Key.Enter) }

        assertEquals(
            listOf(actionData(id = "tap", source = DivActionSource.TAP)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `touch focuses actionable element before tap action`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    text(id = "other", text = "Other", focus = DivFocus()),
                    text(id = "text", text = "Text", focus = focus, action = action(id = "tap")),
                )
            )
        )
        onNodeWithTag("other").performSemanticsAction(SemanticsActions.RequestFocus)

        onNodeWithTag("text").performTouchInput { click() }

        onNodeWithTag("text").assertIsFocused()

        assertEquals(
            listOf(
                actionData(id = "focus", source = DivActionSource.FOCUS),
                actionData(id = "tap", source = DivActionSource.TAP),
            ),
            actionHandler.handledActions
        )
    }

    @Test
    fun `tap preserves input focus when capture focus on action is false`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    input(textVariable = "input", focus = focus),
                    text(
                        id = "text",
                        text = "Text",
                        focus = focus,
                        action = action(id = "tap"),
                        captureFocusOnAction = constant(false)
                    ),
                )
            )
        )

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        onNodeWithTag("text").performTouchInput { click() }

        onNode(hasSetTextAction()).assertIsFocused()

        assertEquals(
            listOf(actionData(id = "tap", source = DivActionSource.TAP)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `tap preserves input focus when capture focus expression becomes false`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    input(textVariable = "input", focus = focus),
                    text(
                        id = "text",
                        text = "Text",
                        focus = focus,
                        action = action(id = "tap"),
                        captureFocusOnAction = booleanExpression("@{capture_focus}")
                    ),
                )
            )
        )

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()
        captureFocus.set(false)

        onNodeWithTag("text").performTouchInput { click() }

        onNode(hasSetTextAction()).assertIsFocused()

        assertEquals(
            listOf(actionData(id = "tap", source = DivActionSource.TAP)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `tap moves focus before action when capture focus expression becomes true`() = runComposeUiTest {
        captureFocus.set(false)
        setCardContent(
            container(
                items = listOf(
                    input(textVariable = "input", focus = focus),
                    text(
                        id = "text",
                        text = "Text",
                        focus = focus,
                        action = action(id = "tap"),
                        captureFocusOnAction = booleanExpression("@{capture_focus}")
                    ),
                )
            )
        )

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()
        captureFocus.set(true)

        onNodeWithTag("text").performTouchInput { click() }

        onNodeWithTag("text").assertIsFocused()
        assertEquals(
            listOf(
                actionData(id = "blur", source = DivActionSource.BLUR),
                actionData(id = "focus", source = DivActionSource.FOCUS),
                actionData(id = "tap", source = DivActionSource.TAP),
            ),
            actionHandler.handledActions
        )
    }

    @Test
    fun `long tap preserves input focus when capture focus on action is false`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    input(textVariable = "input", focus = focus),
                    text(
                        id = "text",
                        text = "Text",
                        focus = focus,
                        longTapActions = listOf(action(id = "long_tap")),
                        captureFocusOnAction = constant(false)
                    ),
                )
            )
        )

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        onNodeWithTag("text").performTouchInput { longClick() }

        onNode(hasSetTextAction()).assertIsFocused()

        assertEquals(
            listOf(actionData(id = "long_tap", source = DivActionSource.LONG_TAP)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `double tap preserves input focus when capture focus on action is false`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    input(textVariable = "input", focus = focus),
                    text(
                        id = "text",
                        text = "Text",
                        focus = focus,
                        doubleTapActions = listOf(action(id = "double_tap")),
                        captureFocusOnAction = constant(false)
                    ),
                )
            )
        )
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        onNodeWithTag("text").performTouchInput { doubleClick() }

        onNode(hasSetTextAction()).assertIsFocused()

        assertEquals(
            listOf(actionData(id = "double_tap", source = DivActionSource.DOUBLE_TAP)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `touch focuses element before long tap action`() = runComposeUiTest {
        setCardContent(
            text(
                id = "text",
                text = "Text",
                focus = focus,
                longTapActions = listOf(action(id = "long_tap")),
            )
        )

        onNodeWithTag("text").performTouchInput { longClick() }

        onNodeWithTag("text").assertIsFocused()

        assertEquals(
            listOf(
                actionData(id = "focus", source = DivActionSource.FOCUS),
                actionData(id = "long_tap", source = DivActionSource.LONG_TAP),
            ),
            actionHandler.handledActions
        )
    }

    @Test
    fun `touch focuses element before double tap action`() = runComposeUiTest {
        setCardContent(
            text(
                id = "text",
                text = "Text",
                focus = focus,
                action = action(id = "tap"),
                doubleTapActions = listOf(action(id = "double_tap")),
            )
        )

        onNodeWithTag("text").performTouchInput { doubleClick() }

        onNodeWithTag("text").assertIsFocused()

        assertEquals(
            listOf(
                actionData(id = "focus", source = DivActionSource.FOCUS),
                actionData(id = "double_tap", source = DivActionSource.DOUBLE_TAP),
            ),
            actionHandler.handledActions
        )
    }

    @Test
    fun `single tap with only double tap actions preserves current focus`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    text(id = "other", text = "Other", focus = DivFocus()),
                    text(
                        id = "text",
                        text = "Text",
                        focus = focus,
                        doubleTapActions = listOf(action(id = "double_tap"))
                    ),
                )
            )
        )
        onNodeWithTag("other").performSemanticsAction(SemanticsActions.RequestFocus)

        onNodeWithTag("text").performTouchInput { click() }
        mainClock.advanceTimeBy(500)

        onNodeWithTag("other").assertIsFocused()
        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `focus callback can enable current tap action`() = runComposeUiTest {
        enabled.set(false)

        setCardContent(
            text(
                id = "text",
                text = "Text",
                focus = DivFocus(onFocus = listOf(action(url = "div-action://set_variable?name=enabled&value=true"))),
                action = action(id = "tap").copy(isEnabled = booleanExpression("@{enabled}")),
            )
        )

        onNodeWithTag("text").performTouchInput { click() }

        assertEquals(
            listOf(actionData(id = "tap", source = DivActionSource.TAP)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `focus callback can disable current tap action`() = runComposeUiTest {
        setCardContent(
            text(
                id = "text",
                text = "Text",
                focus = DivFocus(onFocus = listOf(action(url = "div-action://set_variable?name=enabled&value=false"))),
                action = action(id = "tap").copy(isEnabled = booleanExpression("@{enabled}")),
            )
        )

        onNodeWithTag("text").performTouchInput { click() }

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `losing focus cancels pending keyboard click`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    text(id = "first", text = "First", focus = DivFocus(), action = action(id = "tap")),
                    text(id = "second", text = "Second", focus = DivFocus()),
                )
            )
        )

        onNodeWithTag("first").performSemanticsAction(SemanticsActions.RequestFocus)
        onNodeWithTag("first").performKeyInput { keyDown(Key.Enter) }
        onNodeWithTag("second").performSemanticsAction(SemanticsActions.RequestFocus)
        onNodeWithTag("first").performSemanticsAction(SemanticsActions.RequestFocus)

        onNodeWithTag("first").performKeyInput { keyUp(Key.Enter) }

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `losing focus cancels pending keyboard long click`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    text(
                        id = "first",
                        text = "First",
                        focus = DivFocus(),
                        longTapActions = listOf(action(id = "long_tap"))
                    ),
                    text(id = "second", text = "Second", focus = DivFocus()),
                )
            )
        )

        onNodeWithTag("first").performSemanticsAction(SemanticsActions.RequestFocus)
        onNodeWithTag("first").performKeyInput { keyDown(Key.Enter) }
        onNodeWithTag("second").performSemanticsAction(SemanticsActions.RequestFocus)

        mainClock.advanceTimeBy(1000)
        onNodeWithTag("second").performKeyInput { keyUp(Key.Enter) }

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `tab visits actionable element once`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    text(id = "first", text = "First", focus = focus, action = action(id = "tap")),
                    text(id = "second", text = "Second", focus = focus),
                )
            )
        )

        onNodeWithTag("first").performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        onNodeWithTag("first").performKeyInput { pressKey(Key.Tab) }

        onNodeWithTag("second").assertIsFocused()

        assertEquals(
            listOf(
                actionData(id = "blur", source = DivActionSource.BLUR),
                actionData(id = "focus", source = DivActionSource.FOCUS),
            ),
            actionHandler.handledActions
        )
    }

    @Test
    fun `moving focus dispatches blur before next focus`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    text(id = "first", text = "First", focus = focus),
                    text(id = "second", text = "Second", focus = focus),
                )
            )
        )

        onNodeWithTag("first").performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        onNodeWithTag("second").performSemanticsAction(SemanticsActions.RequestFocus)

        assertEquals(
            listOf(
                actionData(id = "blur", source = DivActionSource.BLUR),
                actionData(id = "focus", source = DivActionSource.FOCUS),
            ),
            actionHandler.handledActions
        )
    }

    @Test
    fun `focusing child does not focus its parent`() = runComposeUiTest {
        setCardContent(
            container(
                focus = focus,
                items = listOf(input(textVariable = "input")),
            )
        )

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `invisible element loses focus once`() = runComposeUiTest {
        setCardContent(
            text(
                id = "text",
                text = "Text",
                focus = focus,
                visibility = visibilityExpression("@{visibility}"),
            )
        )

        onNodeWithTag("text").performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        visibility.set("invisible")
        waitForIdle()

        assertEquals(
            listOf(actionData(id = "blur", source = DivActionSource.BLUR)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `removed element dispatches blur once`() = runComposeUiTest {
        setCardContent(
            text(
                id = "text",
                text = "Text",
                focus = focus,
                visibility = visibilityExpression("@{visibility}"),
            )
        )

        onNodeWithTag("text").performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        visibility.set("gone")
        waitForIdle()

        assertEquals(
            listOf(actionData(id = "blur", source = DivActionSource.BLUR)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `input loses focus when focusable parent becomes invisible`() = runComposeUiTest {
        setCardContent(
            container(
                focus = DivFocus(),
                visibility = visibilityExpression("@{visibility}"),
                items = listOf(input(textVariable = "input")),
            )
        )

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)

        visibility.set("invisible")

        onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun `enter skips input inside invisible ancestor with focusable child`() = runComposeUiTest {
        setCardContent(
            container(
                id = "parent",
                focus = DivFocus(),
                items = listOf(
                    container(
                        visibility = constant(DivVisibility.INVISIBLE),
                        items = listOf(
                            container(focus = DivFocus(), items = listOf(input(textVariable = "input"))),
                        )
                    ),
                    text(id = "after", text = "After", focus = DivFocus()),
                ),
            )
        )

        onNodeWithTag("parent").performSemanticsAction(SemanticsActions.RequestFocus)

        onNodeWithTag("parent").performKeyInput { pressKey(Key.DirectionCenter) }

        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun `tab skips input inside invisible ancestor with focusable child`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    text(id = "before", text = "Before", focus = DivFocus()),
                    container(
                        visibility = constant(DivVisibility.INVISIBLE),
                        items = listOf(
                            container(focus = DivFocus(), items = listOf(input(textVariable = "input"))),
                        )
                    ),
                    text(id = "after", text = "After", focus = DivFocus()),
                )
            )
        )

        onNodeWithTag("before").performSemanticsAction(SemanticsActions.RequestFocus)

        onNodeWithTag("before").performKeyInput { pressKey(Key.Tab) }

        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun `nested input cannot gain focus under invisible ancestor`() = runComposeUiTest {
        setCardContent(
            container(
                visibility = constant(DivVisibility.INVISIBLE),
                items = listOf(
                    container(
                        focus = DivFocus(),
                        items = listOf(
                            input(textVariable = "input"),
                        )
                    )
                ),
            )
        )

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)

        onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun `nested input dispatches blur once when ancestor becomes invisible`() = runComposeUiTest {
        setCardContent(
            container(
                visibility = visibilityExpression("@{visibility}"),
                items = listOf(
                    container(
                        focus = DivFocus(),
                        items = listOf(
                            input(textVariable = "input", focus = focus),
                        )
                    )
                ),
            )
        )

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        runOnIdle { visibility.set("invisible") }
        waitForIdle()

        assertEquals(
            listOf(actionData(id = "blur", source = DivActionSource.BLUR)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `hiding sibling preserves current focus`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    text(id = "outside", text = "Outside", focus = DivFocus()),
                    container(
                        visibility = visibilityExpression("@{visibility}"),
                        items = listOf(
                            input(textVariable = "input"),
                        )
                    ),
                )
            )
        )

        onNodeWithTag("outside").performSemanticsAction(SemanticsActions.RequestFocus)

        runOnIdle { visibility.set("invisible") }

        onNodeWithTag("outside").assertIsFocused()
    }

    @Test
    fun `shift tab skips input inside invisible ancestor with focusable child`() = runComposeUiTest {
        setCardContent(
            container(
                items = listOf(
                    text(id = "before", text = "Before", focus = DivFocus()),
                    container(
                        visibility = constant(DivVisibility.INVISIBLE),
                        items = listOf(
                            container(
                                focus = DivFocus(),
                                items = listOf(input(textVariable = "input")),
                            ),
                        )
                    ),
                    text(id = "after", text = "After", focus = DivFocus()),
                )
            )
        )

        onNodeWithTag("after").performSemanticsAction(SemanticsActions.RequestFocus)

        onNodeWithTag("after").performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.Tab)
            keyUp(Key.ShiftLeft)
        }

        onNodeWithTag("before").assertIsFocused()
    }

    @Test
    fun `revealed nested input can gain focus`() = runComposeUiTest {
        visibility.set("invisible")
        setCardContent(
            container(
                visibility = visibilityExpression("@{visibility}"),
                items = listOf(
                    container(
                        focus = DivFocus(),
                        items = listOf(
                            input(textVariable = "input"),
                        )
                    )
                ),
            )
        )

        runOnIdle { visibility.set("visible") }

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)

        onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun `reactivated input respects visibility changed while inactive`() = runComposeUiTest {
        val active = mutableStateOf(true)
        val divData = data(
            container(
                visibility = visibilityExpression("@{visibility}"),
                items = listOf(input(textVariable = "input")),
            )
        )
        setContentWithDivContext(configuration) {
            // Retain the input for reuse without drawing its detached cursor while inactive.
            val state = remember { SubcomposeLayoutState(SubcomposeSlotReusePolicy(1)) }
            SubcomposeLayout(state) { constraints ->
                val field = if (active.value) {
                    subcompose("input") { DivView(divData) }.single().measure(constraints)
                } else {
                    null
                }
                layout(field?.width ?: constraints.minWidth, field?.height ?: constraints.minHeight) {
                    field?.place(0, 0)
                }
            }
        }
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        onNode(hasSetTextAction()).assertIsFocused()
        runOnIdle { active.value = false }
        onNode(hasSetTextAction()).assertDoesNotExist()
        visibility.set("invisible")
        runOnIdle { active.value = true }

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)

        onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun `captured input loses focus when parent becomes invisible`() = runComposeUiTest {
        val requester = FocusRequester()
        setContentWithDivContext(configuration) {
            DivView(
                data = data(
                    container(
                        visibility = visibilityExpression("@{visibility}"),
                        items = listOf(input(textVariable = "input", focus = focus)),
                    )
                ),
                modifier = Modifier.focusRequester(requester),
            )
        }
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        runOnIdle { assertTrue(requester.captureFocus()) }
        actionHandler.reset()

        visibility.set("invisible")

        onNode(hasSetTextAction()).assertIsNotFocused()

        assertEquals(
            listOf(actionData(id = "blur", source = DivActionSource.BLUR)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `revealing nested parent keeps invisible ancestor focus restriction`() = runComposeUiTest {
        visibility.set("invisible")
        setCardContent(
            container(
                visibility = constant(DivVisibility.INVISIBLE),
                items = listOf(
                    container(
                        focus = DivFocus(),
                        visibility = visibilityExpression("@{visibility}"),
                        items = listOf(input(textVariable = "input")),
                    )
                ),
            )
        )
        visibility.set("visible")

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)

        onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun `input loses focus when revealed ancestor becomes invisible again`() = runComposeUiTest {
        visibility.set("invisible")
        setCardContent(
            container(
                visibility = visibilityExpression("@{visibility}"),
                items = listOf(
                    container(
                        focus = DivFocus(),
                        items = listOf(
                            input(textVariable = "input", focus = focus),
                        )
                    )
                ),
            )
        )
        visibility.set("visible")
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        actionHandler.reset()

        visibility.set("invisible")

        onNode(hasSetTextAction()).assertIsNotFocused()

        assertEquals(
            listOf(actionData(id = "blur", source = DivActionSource.BLUR)),
            actionHandler.handledActions
        )
    }

    @Test
    fun `input cannot gain focus under constant invisible parent`() = runComposeUiTest {
        setCardContent(
            container(
                visibility = constant(DivVisibility.INVISIBLE),
                items = listOf(input(textVariable = "input")),
            )
        )

        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)

        onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun `input cursor position is preserved when parent becomes invisible`() = runComposeUiTest {
        variables.putOrUpdate(Variable.StringVariable("input", "Text"))
        setCardContent(
            container(
                visibility = visibilityExpression("@{visibility}"),
                items = listOf(input(textVariable = "input")),
            )
        )
        val field = onNode(hasSetTextAction())
        field.performSemanticsAction(SemanticsActions.RequestFocus)
        field.performTextInputSelection(TextRange(1))

        visibility.set("invisible")

        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(1)))
    }

    @Test
    fun `input cursor position is preserved when constant visibility becomes expression`() = runComposeUiTest {
        variables.putOrUpdate(Variable.StringVariable("input", "Text"))
        val child = input(textVariable = "input")
        val model = mutableStateOf(data(container(items = listOf(child))))
        setContentWithDivContext(configuration) { DivView(model.value) }
        val field = onNode(hasSetTextAction())
        field.performSemanticsAction(SemanticsActions.RequestFocus)
        field.performTextInputSelection(TextRange(1))

        runOnIdle {
            model.value = data(
                container(
                    visibility = visibilityExpression("@{visibility}"),
                    items = listOf(child),
                )
            )
        }

        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(1)))
    }

    @Test
    fun `input cursor position is preserved when visibility expression becomes constant`() = runComposeUiTest {
        variables.putOrUpdate(Variable.StringVariable("input", "Text"))
        val child = input(textVariable = "input")
        val model = mutableStateOf(
            data(
                container(
                    visibility = visibilityExpression("@{visibility}"),
                    items = listOf(child),
                )
            )
        )
        setContentWithDivContext(configuration) { DivView(model.value) }
        val field = onNode(hasSetTextAction())
        field.performSemanticsAction(SemanticsActions.RequestFocus)
        field.performTextInputSelection(TextRange(1))

        runOnIdle { model.value = data(container(items = listOf(child))) }

        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(1)))
    }

    @Test
    fun `focus actions resolve local variables`() = runComposeUiTest {
        setCardContent(
            text(
                id = "text",
                text = expression("@{value}"),
                variables = listOf(variable("value", "Before")),
                focus = DivFocus(onFocus = listOf(action(url = "div-action://set_variable?name=value&value=After"))),
            )
        )

        onNodeWithTag("text").performSemanticsAction(SemanticsActions.RequestFocus)

        onNodeWithTag("text").assertTextEquals("After")
    }

    private fun ComposeUiTest.setCardContent(content: Div) {
        setDivContent(configuration, content)
    }
}
