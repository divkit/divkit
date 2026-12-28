package com.yandex.div.compose.animation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.model.DivPatch
import com.yandex.div.test.model.action
import com.yandex.div.test.model.animatorStartAction
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.numberAnimator
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivViewWithAnimatorPatchTest : ComposeTestBase() {
    private val divContext = createDivContext(divConfiguration { })

    @Test
    fun `sibling patch keeps animator and its local variable`() = runComposeUiTest {
        mainClock.autoAdvance = false
        val data = data(container(items = listOf(
            target(endValue = 10.0, initialValue = 1L),
            text(id = SIBLING_ID, text = "Before"),
        )))
        setDivContent(divContext, data)

        assertTrue(applyPatch(data, DivPatch(changes = listOf(
            DivPatch.Change(SIBLING_ID, listOf(text(id = SIBLING_ID, text = "After")))
        ))))
        onNodeWithTag(SIBLING_ID).assertTextEquals("After")
        onNodeWithTag(TARGET_ID).performClick()
        finishAnimation()

        onNodeWithTag(TARGET_ID).assertTextEquals("10")
    }

    @Test
    fun `target patch uses new animator and local variable`() = runComposeUiTest {
        mainClock.autoAdvance = false
        val data = data(target(endValue = 10.0, initialValue = 1L))
        setDivContent(divContext, data)

        assertTrue(applyPatch(data, DivPatch(changes = listOf(
            DivPatch.Change(TARGET_ID, listOf(target(endValue = 20.0, initialValue = 2L)))
        ))))
        onNodeWithTag(TARGET_ID).assertTextEquals("2")
        onNodeWithTag(TARGET_ID).performClick()
        finishAnimation()

        onNodeWithTag(TARGET_ID).assertTextEquals("20")
    }

    private fun ComposeUiTest.applyPatch(data: DivData, patch: DivPatch): Boolean {
        val result = runOnIdle {
            runBlocking { divContext.patcher.applyPatch(data, patch) }
        }
        repeat(2) {
            mainClock.advanceTimeByFrame()
            waitForIdle()
        }
        return result
    }

    private fun ComposeUiTest.finishAnimation() {
        mainClock.advanceTimeByFrame()
        waitForIdle()
        mainClock.advanceTimeBy(ANIMATION_DURATION)
        waitForIdle()
    }

    private fun target(endValue: Double, initialValue: Long): Div = text(
        action = action(
            scopeId = TARGET_ID,
            typed = animatorStartAction(ANIMATOR_ID),
        ),
        animators = listOf(numberAnimator(
            duration = ANIMATION_DURATION,
            endValue = endValue,
            id = ANIMATOR_ID,
            variableName = VALUE,
        )),
        id = TARGET_ID,
        text = expression("@{$VALUE}"),
        variables = listOf(variable(VALUE, initialValue)),
    )

    private companion object {
        const val ANIMATION_DURATION = 160L
        const val ANIMATOR_ID = "animator"
        const val SIBLING_ID = "sibling"
        const val TARGET_ID = "target"
        const val VALUE = "value"
    }
}
