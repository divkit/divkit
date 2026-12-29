package com.yandex.div.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.actions.RecordingFocusManager
import com.yandex.div.compose.actions.RecordingKeyboardController
import com.yandex.div.model.DivData
import com.yandex.div.model.DivFocus
import com.yandex.div.model.DivTrigger
import com.yandex.div.test.model.action
import com.yandex.div.test.model.clearFocusAction
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.input
import com.yandex.div.test.model.slider
import com.yandex.div.test.model.text
import com.yandex.div.test.model.trigger
import com.yandex.div.test.model.variable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivViewClearFocusTest : ComposeTestBase() {
    private val actions = TestExternalActionHandler()
    private val reporter = TestReporter()
    private val keyboard = RecordingKeyboardController()
    private val visible = mutableStateOf(true)
    private val currentKeyboard = mutableStateOf<SoftwareKeyboardController?>(keyboard)
    private val currentFocusManager = mutableStateOf<FocusManager?>(null)
    private val focus = DivFocus(
        onFocus = listOf(action(id = "focus")),
        onBlur = listOf(action(id = "blur")),
    )
    private val card = data(
        input(id = "input", textVariable = "input", focus = focus),
        variables = listOf(variable("input", "Text")),
    )
    private val otherCard = data(
        input(id = "other", textVariable = "input", focus = focus),
        variables = listOf(variable("input", "Other")),
    )
    private val divContext by lazy {
        createDivContext(
            configuration = divConfiguration {
                actionHandler = actions
                reporter = this@DivViewClearFocusTest.reporter
            },
        )
    }
    private val clearAction = action(typed = clearFocusAction())

    @Test
    fun `clear focus blurs the focused input once`() = runComposeUiTest {
        setCardContent()
        requestFocus()

        clearFocus()

        inputNode("input").assertIsNotFocused()
        assertEquals(listOf(actionData(id = "blur", source = DivActionSource.BLUR)), actions.handledActions)
    }

    @Test
    fun `repeated clear focus does not dispatch extra blur`() = runComposeUiTest {
        setCardContent()
        requestFocus()
        clearFocus()
        actions.reset()

        clearFocus()

        assertEquals(emptyList(), actions.handledActions)
    }

    @Test
    fun `clear focus without focused input does not dispatch blur`() = runComposeUiTest {
        setCardContent()

        clearFocus()

        assertEquals(emptyList(), actions.handledActions)
    }

    @Test
    fun `disabled clear focus preserves focus`() = runComposeUiTest {
        setCardContent()
        requestFocus()
        keyboard.reset()

        runOnIdle {
            divContext.debugFeatures.performAction(card,
                action(isEnabled = false, typed = clearFocusAction()))
        }

        inputNode("input").assertIsFocused()
        assertEquals(0, keyboard.showCalls)
        assertEquals(0, keyboard.hideCalls)
        assertEquals(emptyList(), actions.handledActions)
    }

    @Test
    fun `clear focus releases captured input focus`() = runComposeUiTest {
        val requester = FocusRequester()
        setCardContent(Modifier.focusRequester(requester))
        requestFocus()
        runOnIdle { assertTrue(requester.captureFocus()) }

        clearFocus()

        inputNode("input").assertIsNotFocused()
    }

    @Test
    fun `clear focus hides the software keyboard`() = runComposeUiTest {
        setCardContent()
        requestFocus()

        clearFocus()

        assertEquals(1, keyboard.hideCalls)
    }

    @Test
    fun `clear focus hides keyboard even without focused input`() = runComposeUiTest {
        setCardContent()

        clearFocus()

        assertEquals(1, keyboard.hideCalls)
    }

    @Test
    fun `clear focus does not blur another card`() = runComposeUiTest {
        setCardContent()
        requestFocus("other")

        clearFocus()

        inputNode("other").assertIsFocused()
        assertEquals(emptyList(), actions.handledActions)
    }

    @Test
    fun `clear focus on second card does not blur first card`() = runComposeUiTest {
        setCardContent()
        requestFocus()

        runOnIdle { divContext.debugFeatures.performAction(otherCard, clearAction) }

        inputNode("input").assertIsFocused()
        assertEquals(emptyList(), actions.handledActions)
    }

    @Test
    fun `clear focus preserves host input outside the card`() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDivContext provides divContext) {
                Column {
                    BasicTextField(value = "Host", onValueChange = {}, modifier = Modifier.testTag("host"))
                    DivView(card)
                }
            }
        }
        onNodeWithTag("host").performSemanticsAction(SemanticsActions.RequestFocus)
        onNodeWithTag("host").assertIsFocused()

        clearFocus()

        onNodeWithTag("host").assertIsFocused()
        assertEquals(emptyList(), actions.handledActions)
    }

    @Test
    fun `clear focus blurs focusable text once`() = runComposeUiTest {
        val textCard = data(text(id = "text", text = "Text", focus = focus))
        setCardContent(data = textCard)
        onNodeWithTag("text").performSemanticsAction(SemanticsActions.RequestFocus)
        onNodeWithTag("text").assertIsFocused()
        actions.reset()

        runOnIdle { divContext.debugFeatures.performAction(textCard, clearAction) }

        onNodeWithTag("text").assertIsNotFocused()
        assertEquals(listOf(actionData(id = "blur", source = DivActionSource.BLUR)), actions.handledActions)
    }

    @Test
    fun `clear focus blurs slider once`() = runComposeUiTest {
        val sliderCard = data(slider(id = "slider", focus = focus))
        setCardContent(data = sliderCard)
        onNodeWithTag("slider").performSemanticsAction(SemanticsActions.RequestFocus)
        onNodeWithTag("slider").assertIsFocused()
        actions.reset()

        runOnIdle { divContext.debugFeatures.performAction(sliderCard, clearAction) }

        onNodeWithTag("slider").assertIsNotFocused()
        assertEquals(listOf(actionData(id = "blur", source = DivActionSource.BLUR)), actions.handledActions)
    }

    @Test
    fun `clear focus after leaving composition reports error and preserves other card`() = runComposeUiTest {
        reporter.failOnError = false
        setCardContent()
        requestFocus()
        runOnIdle { visible.value = false }
        requestFocus("other")

        clearFocus()

        inputNode("other").assertIsFocused()
        assertEquals(listOf("No focus manager is bound for clear_focus action"), reporter.errors)
        assertEquals(emptyList(), actions.handledActions)
    }

    @Test
    fun `clear focus works after reentering composition`() = runComposeUiTest {
        setCardContent()
        runOnIdle { visible.value = false }
        runOnIdle { visible.value = true }
        requestFocus()

        clearFocus()

        inputNode("input").assertIsNotFocused()
    }

    @Test
    fun `clear focus works for a nested input after a focusable sibling`() = runComposeUiTest {
        val nestedCard = data(container(items = listOf(
            input(id = "first", textVariable = "input", focus = focus),
            container(items = listOf(input(id = "input", textVariable = "input", focus = focus))),
        )), variables = listOf(variable("input", "Text")))
        setCardContent(data = nestedCard)
        requestFocus()

        runOnIdle { divContext.debugFeatures.performAction(nestedCard, clearAction) }

        inputNode("input").assertIsNotFocused()
        assertEquals(listOf(actionData(id = "blur", source = DivActionSource.BLUR)), actions.handledActions)
    }

    @Test
    fun `clear focus invoked from on focus callback blurs the input`() = runComposeUiTest {
        val callbackCard = data(input(
            id = "input", textVariable = "input",
            focus = DivFocus(onFocus = listOf(clearAction), onBlur = listOf(action(id = "blur"))),
        ), variables = listOf(variable("input", "Text")))
        setCardContent(data = callbackCard)

        inputNode("input").performSemanticsAction(SemanticsActions.RequestFocus)

        inputNode("input").assertIsNotFocused()
        assertEquals(listOf(actionData(id = "blur", source = DivActionSource.BLUR)), actions.handledActions)
    }

    @Test
    fun `clear focus invoked again from blur callback does not refocus input`() = runComposeUiTest {
        val callbackCard = data(input(
            id = "input", textVariable = "input",
            focus = DivFocus(onBlur = listOf(clearAction, action(id = "blur"))),
        ), variables = listOf(variable("input", "Text")))
        setCardContent(data = callbackCard)
        requestFocus()

        runOnIdle { divContext.debugFeatures.performAction(callbackCard, clearAction) }

        inputNode("input").assertIsNotFocused()
        assertEquals(listOf(actionData(id = "blur", source = DivActionSource.BLUR)), actions.handledActions)
    }

    @Test
    fun `clear focus uses replacement software keyboard controller`() = runComposeUiTest {
        setCardContent()
        requestFocus()
        keyboard.reset()
        val replacement = RecordingKeyboardController()
        runOnIdle { currentKeyboard.value = replacement }

        clearFocus()

        inputNode("input").assertIsNotFocused()
        assertEquals(1, replacement.hideCalls)
        assertEquals(0, keyboard.showCalls)
        assertEquals(0, keyboard.hideCalls)
    }

    @Test
    fun `clear focus uses replacement focus manager`() = runComposeUiTest {
        setCardContent()
        requestFocus()
        val replacement = RecordingFocusManager()
        runOnIdle { currentFocusManager.value = replacement }

        clearFocus()

        assertEquals(listOf(true), replacement.clearCalls)
    }

    @Test
    fun `tap action clears input focus without focusing the button`() = runComposeUiTest {
        val actionCard = data(container(items = listOf(
            input(id = "input", textVariable = "input", focus = focus),
            text(id = "clear", text = "Clear focus", action = clearAction),
        )), variables = listOf(variable("input", "Text")))
        setCardContent(data = actionCard)
        requestFocus()

        onNodeWithTag("clear").performClick()

        inputNode("input").assertIsNotFocused()
        assertEquals(listOf(actionData(id = "blur", source = DivActionSource.BLUR)), actions.handledActions)
    }

    @Test
    fun `clear focus blurs first occurrence of shared data once`() = runComposeUiTest {
        setSharedContent()
        requestFocus("first")

        clearFocus()

        inputNode("first").assertIsNotFocused()
        inputNode("second").assertIsNotFocused()
        assertEquals(listOf(actionData(id = "blur", source = DivActionSource.BLUR)), actions.handledActions)
        assertEquals(1, keyboard.hideCalls)
    }

    @Test
    fun `clear focus blurs second occurrence of shared data once`() = runComposeUiTest {
        setSharedContent()
        requestFocus("second")

        clearFocus()

        inputNode("first").assertIsNotFocused()
        inputNode("second").assertIsNotFocused()
        assertEquals(listOf(actionData(id = "blur", source = DivActionSource.BLUR)), actions.handledActions)
        assertEquals(1, keyboard.hideCalls)
    }

    @Test
    fun `clear focus survives removal of another occurrence of the same data`() = runComposeUiTest {
        setSharedContent()
        runOnIdle { visible.value = false }
        requestFocus("second")

        clearFocus()

        inputNode("second").assertIsNotFocused()
        assertEquals(listOf(actionData(id = "blur", source = DivActionSource.BLUR)), actions.handledActions)
    }

    @Test
    fun `initial clear focus trigger runs without unavailable service error`() = runComposeUiTest {
        reporter.failOnError = false
        val triggerCard = card.copy(variableTriggers = listOf(trigger(clearAction, "@{true}")))

        setCardContent(data = triggerCard)

        waitForIdle()
        assertEquals(emptyList(), reporter.errors)
        assertEquals(1, keyboard.hideCalls)
    }

    @Test
    fun `clear focus trigger runs when card reenters composition`() = runComposeUiTest {
        reporter.failOnError = false
        val triggerCard = card.copy(variableTriggers = listOf(
            trigger(clearAction, "@{true}", DivTrigger.Mode.ON_VARIABLE),
        ))
        setCardContent(data = triggerCard)
        waitForIdle()
        assertEquals(emptyList(), reporter.errors)
        keyboard.reset()
        runOnIdle { visible.value = false }

        runOnIdle { visible.value = true }

        waitForIdle()
        assertEquals(emptyList(), reporter.errors)
        assertEquals(1, keyboard.hideCalls)
    }

    @Test
    fun `clear focus after replacing focused card data`() = runComposeUiTest {
        val replacement = card.copy(variables = listOf(variable("input", "Replacement")))
        val currentData = mutableStateOf(card)
        setContent {
            CompositionLocalProvider(
                LocalDivContext provides divContext,
                LocalSoftwareKeyboardController provides keyboard,
            ) {
                DivView(currentData.value)
            }
        }
        requestFocus()

        runOnIdle { currentData.value = replacement }
        inputNode("input").assertIsFocused()
        actions.reset()
        runOnIdle { divContext.debugFeatures.performAction(replacement, clearAction) }

        inputNode("input").assertIsNotFocused()
        assertEquals(listOf(actionData(id = "blur", source = DivActionSource.BLUR)), actions.handledActions)
    }

    @Test
    fun `initial clear focus trigger blurs retained input after card replacement`() = runComposeUiTest {
        reporter.failOnError = false
        val replacement = card.copy(
            variables = listOf(variable("input", "Replacement")),
            variableTriggers = listOf(trigger(clearAction, "@{true}")),
        )
        val currentData = mutableStateOf(card)
        setContent {
            CompositionLocalProvider(
                LocalDivContext provides divContext,
                LocalSoftwareKeyboardController provides keyboard,
            ) {
                DivView(currentData.value)
            }
        }
        requestFocus()

        runOnIdle { currentData.value = replacement }

        inputNode("input").assertIsNotFocused()
        assertEquals(listOf(actionData(id = "blur", source = DivActionSource.BLUR)), actions.handledActions)
        assertEquals(emptyList(), reporter.errors)
        assertEquals(1, keyboard.hideCalls)
    }

    private fun ComposeUiTest.setCardContent(modifier: Modifier = Modifier, data: DivData = card) {
        setContent {
            CompositionLocalProvider(
                LocalDivContext provides divContext,
                LocalSoftwareKeyboardController provides currentKeyboard.value,
                LocalFocusManager provides (currentFocusManager.value ?: LocalFocusManager.current),
            ) {
                Column {
                    if (visible.value) DivView(data, modifier)
                    DivView(otherCard)
                }
            }
        }
    }

    private fun ComposeUiTest.setSharedContent() {
        reporter.failOnError = false
        setContent {
            CompositionLocalProvider(
                LocalDivContext provides divContext,
                LocalSoftwareKeyboardController provides keyboard,
            ) {
                Column {
                    if (visible.value) DivView(card, Modifier.testTag("first"))
                    DivView(card, Modifier.testTag("second"))
                }
            }
        }
        waitForIdle()
        reporter.failOnError = true
        assertEquals(
            listOf("DivViewContext is already used in another composition. This may lead to undefined behavior."),
            reporter.popErrors(),
        )
    }

    private fun ComposeUiTest.requestFocus(id: String = "input") {
        inputNode(id).performTouchInput { click() }
        inputNode(id).assertIsFocused()
        actions.reset()
    }

    private fun ComposeUiTest.inputNode(id: String) =
        onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(id)))

    private fun ComposeUiTest.clearFocus() {
        runOnIdle { divContext.debugFeatures.performAction(card, clearAction) }
    }
}
