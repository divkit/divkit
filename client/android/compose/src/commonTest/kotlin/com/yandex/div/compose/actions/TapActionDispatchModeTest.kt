package com.yandex.div.compose.actions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivConfiguration
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TapActionDispatchMode
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivPatch
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.arrayExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.visibilityExpression
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TapActionDispatchModeTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val variableController = DivVariableController()

    private val handledActions: List<DivActionData>
        get() = actionHandler.handledActions

    private val defaultConfiguration = divConfiguration {
        actionHandler = this@TapActionDispatchModeTest.actionHandler
        reporter = TestReporter()
        variableController = this@TapActionDispatchModeTest.variableController
    }

    private val deferredConfiguration = divConfiguration(configuration = defaultConfiguration) {
        tapActionDispatchMode = TapActionDispatchMode.AFTER_NEXT_FRAME
    }

    @Test
    fun `tap actions run during the touch event by default`() = runComposeUiTest {
        setCardContent(defaultConfiguration, button())

        onNodeWithText("button").performClick()

        assertEquals(listOf(actionData(url = "test://tap")), handledActions)
    }

    @Test
    fun `tap actions run after the next frame`() = runComposeUiTest {
        setCardContent(deferredConfiguration, button())

        onNodeWithText("button").performClick()

        assertEquals(emptyList(), handledActions)

        mainClock.advanceTimeByFrame()

        assertEquals(listOf(actionData(url = "test://tap")), handledActions)
    }

    @Test
    fun `double tap actions run after the next frame`() = runComposeUiTest {
        setCardContent(
            deferredConfiguration,
            text(
                doubleTapActions = listOf(action(url = "test://double_tap")),
                text = constant("button"),
            )
        )

        onNodeWithText("button").performTouchInput { doubleClick() }

        assertEquals(emptyList(), handledActions)

        mainClock.advanceTimeByFrame()

        assertEquals(
            listOf(actionData(source = DivActionSource.DOUBLE_TAP, url = "test://double_tap")),
            handledActions
        )
    }

    @Test
    fun `press end actions run before deferred tap actions`() = runComposeUiTest {
        setCardContent(
            deferredConfiguration,
            text(
                action = action(url = "test://tap"),
                pressEndActions = listOf(action(url = "test://end")),
                text = constant("button"),
            )
        )

        onNodeWithText("button").performClick()

        val pressEnd = actionData(source = DivActionSource.GESTURE, url = "test://end")
        assertEquals(listOf(pressEnd), handledActions)

        mainClock.advanceTimeByFrame()

        assertEquals(listOf(pressEnd, actionData(url = "test://tap")), handledActions)
    }

    @Test
    fun `actions triggered through semantics run immediately`() = runComposeUiTest {
        setCardContent(deferredConfiguration, button())

        onNodeWithText("button").performSemanticsAction(SemanticsActions.OnClick) { it() }

        assertEquals(listOf(actionData(url = "test://tap")), handledActions)
    }

    @Test
    fun `deferred tap actions are dropped when the element is removed before the next frame`() =
        runComposeUiTest {
            val visibility = Variable.StringVariable("visibility", "visible")
            variableController.declare(visibility)
            setCardContent(
                deferredConfiguration,
                text(
                    action = action(url = "test://tap"),
                    text = constant("button"),
                    visibility = visibilityExpression("@{visibility}"),
                )
            )

            onNodeWithText("button").performClick()
            visibility.set("gone")
            mainClock.advanceTimeByFrame()

            onNodeWithText("button").assertDoesNotExist()
            assertEquals(emptyList(), handledActions)
        }

    @Test
    fun `deferred tap actions are dropped when the built item is replaced before the next frame`() =
        runComposeUiTest {
            val elements = Variable.ArrayVariable(
                "elements",
                jsonArray(jsonObject("id" to "first")),
            )
            variableController.declare(elements)
            setCardContent(
                deferredConfiguration,
                container(
                    itemBuilder = itemBuilder(
                        data = arrayExpression("@{elements}"),
                        prototypes = listOf(
                            prototype(
                                div = text(
                                    action = action(url = "test://tap"),
                                    text = expression("@{it.getString('id')}"),
                                )
                            )
                        )
                    )
                )
            )

            onNodeWithText("first").performClick()
            elements.set(jsonArray(jsonObject("id" to "second")))
            mainClock.advanceTimeByFrame()

            onNodeWithText("second").assertExists()
            assertEquals(emptyList(), handledActions)
        }

    @Test
    fun `deferred tap actions are dropped when the card is replaced before the next frame`() =
        runComposeUiTest {
            var card by mutableStateOf(data(button(url = "test://first")))
            setContentWithDivContext(deferredConfiguration) { DivView(card) }
            stopClock()

            onNodeWithText("button").performClick()
            card = data(button(url = "test://second"))
            mainClock.advanceTimeByFrame()

            assertEquals(emptyList(), handledActions)

            onNodeWithText("button").performClick()
            mainClock.advanceTimeByFrame()

            assertEquals(listOf(actionData(url = "test://second")), handledActions)
        }

    @Test
    fun `deferred tap action finds its scope after a patch recreates the tapped container`() =
        runComposeUiTest {
            val card = data(container(items = listOf(group("first"), group("second"))))
            val divContext = createDivContext(deferredConfiguration)
            setDivContent(divContext, card)
            stopClock()

            onNodeWithTag("first").performClick()
            val patch = DivPatch(changes = listOf(
                DivPatch.Change("first_label", listOf(text(id = "first_label", text = "After")))
            ))
            assertTrue(runBlocking { divContext.patcher.applyPatch(card, patch) })
            repeat(2) { mainClock.advanceTimeByFrame() }

            onNodeWithTag("first_label").assertTextEquals("After")
            onNodeWithText("first changed").assertExists()
            onNodeWithText("second initial").assertExists()
        }

    @Test
    fun `configuration built from another one keeps its dispatch mode`() {
        val configuration = divConfiguration(configuration = deferredConfiguration) {}

        assertEquals(TapActionDispatchMode.AFTER_NEXT_FRAME, configuration.tapActionDispatchMode)
    }

    private fun button(url: String = "test://tap"): Div = text(
        action = action(url = url),
        text = constant("button"),
    )

    /** A tap changes the variable of the `target` element that is closest to the tapped group. */
    private fun group(id: String): Div = container(
        action = action(
            scopeId = "target",
            url = "div-action://set_variable?name=state&value=changed",
        ),
        id = id,
        items = listOf(
            text(
                id = "target",
                text = expression("$id @{state}"),
                variables = listOf(variable("state", "initial")),
            ),
            text(id = "${id}_label", text = "Before"),
        ),
    )

    private fun ComposeUiTest.setCardContent(configuration: DivConfiguration, content: Div) {
        setDivContent(configuration, content)
        stopClock()
    }

    private fun ComposeUiTest.stopClock() {
        waitForIdle()
        mainClock.autoAdvance = false
    }
}
