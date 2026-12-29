package com.yandex.div.compose.actions

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.test.model.action
import com.yandex.div.test.model.data
import com.yandex.div.test.model.hapticAction
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivViewWithHapticTest : ComposeTestBase() {
    private val hapticFeedback = RecordingHapticFeedback()
    private val currentFeedback = mutableStateOf(hapticFeedback)
    private val isVisible = mutableStateOf(true)
    private val reporter = TestReporter()
    private val card = data(text(text = "button", action = action(typed = hapticAction())))

    private val divContext = createDivContext(
        divConfiguration { reporter = this@DivViewWithHapticTest.reporter }
    )

    @Test
    fun `action performs haptic feedback`() = runComposeUiTest {
        setCardContent()

        onNodeWithText("button").performClick()

        assertEquals(listOf(HapticFeedbackType.SegmentFrequentTick), hapticFeedback.events)
    }

    @Test
    fun `action after leaving composition reports error without haptic feedback`() = runComposeUiTest {
        reporter.failOnError = false
        setCardContent()
        runOnIdle { isVisible.value = false }

        runOnIdle {
            divContext.debugFeatures.performAction(card, action(typed = hapticAction()))
        }

        assertTrue(hapticFeedback.events.isEmpty())
        assertEquals(listOf("No haptic feedback is bound for haptic action"), reporter.errors)
    }

    @Test
    fun `action uses the new LocalHapticFeedback`() = runComposeUiTest {
        val newFeedback = RecordingHapticFeedback()
        setCardContent()
        runOnIdle { currentFeedback.value = newFeedback }

        onNodeWithText("button").performClick()

        assertEquals(listOf(HapticFeedbackType.SegmentFrequentTick), newFeedback.events)
        assertTrue(hapticFeedback.events.isEmpty())
    }

    private fun ComposeUiTest.setCardContent() {
        setContent {
            CompositionLocalProvider(
                LocalDivContext provides divContext,
                LocalHapticFeedback provides currentFeedback.value
            ) {
                if (isVisible.value) {
                    DivView(card)
                }
            }
        }
    }
}
