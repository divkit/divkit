package com.yandex.div.compose.actions

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivAction
import com.yandex.div.test.model.action
import com.yandex.div.test.model.animatorStartAction
import com.yandex.div.test.model.animatorStopAction
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.numberAnimator
import com.yandex.div.test.model.text
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.variable
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class AnimatorActionHandlerTest : ActionHandlerTestBase() {
    private val divContext = createDivContext(
        divConfiguration { reporter = this@AnimatorActionHandlerTest.reporter }
    )

    private val card = data(container(items = listOf(target("first"), target("second"))))

    override val root = divContext.getViewContext(card).rootLocalComponent

    @Test
    fun `start action starts animator in its scope`() = runComposeUiTest {
        val start = animatorStartAction(ANIMATOR_ID, endValue = typedValue(20L))

        performActions(action(scopeId = "second", typed = start))

        onNodeWithTag("first").assertTextEquals("0")
        onNodeWithTag("second").assertTextEquals("20")
    }

    @Test
    fun `stop action stops animator in its scope`() = runComposeUiTest {
        performActions(
            action(scopeId = "first", typed = animatorStartAction(ANIMATOR_ID)),
            action(scopeId = "second", typed = animatorStartAction(ANIMATOR_ID)),
            action(scopeId = "first", typed = animatorStopAction(ANIMATOR_ID)),
        )

        onNodeWithTag("first").assertTextEquals("1")
        onNodeWithTag("second").assertTextEquals("10")
    }

    @Test
    fun `animator action without scope is ignored`() = runComposeUiTest {
        performActions(action(typed = animatorStartAction(ANIMATOR_ID)))

        onNodeWithTag("first").assertTextEquals("0")
        onNodeWithTag("second").assertTextEquals("0")
    }

    private fun ComposeUiTest.performActions(vararg actions: DivAction) {
        mainClock.autoAdvance = false
        setDivContent(divContext, card)
        runOnIdle { actions.forEach { handle(it) } }
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(DURATION)
        waitForIdle()
    }

    private fun target(id: String) = text(
        id = id,
        text = expression("@{value}"),
        variables = listOf(variable("value", 0L)),
        animators = listOf(
            numberAnimator(
                id = ANIMATOR_ID,
                variableName = "value",
                duration = DURATION,
                startValue = 1.0,
                endValue = 10.0,
            )
        ),
    )

    private companion object {
        const val ANIMATOR_ID = "animator"
        const val DURATION = 160L
    }
}
