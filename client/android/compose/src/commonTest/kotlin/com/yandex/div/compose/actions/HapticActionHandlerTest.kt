package com.yandex.div.compose.actions

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.model.DivActionHaptic
import com.yandex.div.test.model.action
import com.yandex.div.test.model.data
import com.yandex.div.test.model.hapticAction
import com.yandex.div.test.model.text
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class HapticActionHandlerTest : ActionHandlerTestBase() {
    private val hapticFeedback = RecordingHapticFeedback()

    private val viewContext = createDivContext(
        divConfiguration {
            reporter = this@HapticActionHandlerTest.reporter
        }
    ).getViewContext(data(text(text = "Root")))

    override val root = viewContext.rootLocalComponent

    @BeforeTest
    fun setUp() {
        viewContext.component.hapticFeedbackStorage.register(hapticFeedback)
    }

    @Test
    fun `light action performs frequent tick`() {
        handle(DivActionHaptic.Feedback.LIGHT)

        assertEquals(listOf(HapticFeedbackType.SegmentFrequentTick), hapticFeedback.events)
    }

    @Test
    fun `medium action performs context click`() {
        handle(DivActionHaptic.Feedback.MEDIUM)

        assertEquals(listOf(HapticFeedbackType.ContextClick), hapticFeedback.events)
    }

    @Test
    fun `heavy action performs long press`() {
        handle(DivActionHaptic.Feedback.HEAVY)

        assertEquals(listOf(HapticFeedbackType.LongPress), hapticFeedback.events)
    }

    @Test
    fun `success action performs confirm`() {
        handle(DivActionHaptic.Feedback.SUCCESS)

        assertEquals(listOf(HapticFeedbackType.Confirm), hapticFeedback.events)
    }

    @Test
    fun `error action performs reject`() {
        handle(DivActionHaptic.Feedback.ERROR)

        assertEquals(listOf(HapticFeedbackType.Reject), hapticFeedback.events)
    }

    private fun handle(feedback: DivActionHaptic.Feedback) {
        handle(action(typed = hapticAction(feedback)))
    }
}
