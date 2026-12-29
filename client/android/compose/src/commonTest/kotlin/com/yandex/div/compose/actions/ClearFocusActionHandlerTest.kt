package com.yandex.div.compose.actions

import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.SoftwareKeyboardController
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.focus.RootFocusBindingStorage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ClearFocusActionHandlerTest {
    private val reporter = TestReporter()
    private val storage = RootFocusBindingStorage()
    private val handler = ClearFocusActionHandler(storage, reporter)

    @Test
    fun `waits for the first root binding`() {
        val focusManager = RecordingFocusManager()
        val keyboard = RecordingKeyboardController()

        handler.handle()
        assertEquals(emptyList(), reporter.errors)
        assertEquals(0, keyboard.hideCalls)

        bindRoot(focusManager, keyboard, hasFocus = true)

        assertEquals(listOf(true), focusManager.clearCalls)
        assertEquals(0, keyboard.showCalls)
        assertEquals(1, keyboard.hideCalls)
    }

    @Test
    fun `clears each focused manager once and hides all keyboards`() {
        val first = RecordingFocusManager()
        val second = RecordingFocusManager()
        val unfocused = RecordingFocusManager()
        val sharedKeyboard = RecordingKeyboardController()
        val unfocusedKeyboard = RecordingKeyboardController()
        bindRoot(first, sharedKeyboard, hasFocus = true)
        bindRoot(first, sharedKeyboard, hasFocus = true)
        bindRoot(second, null, hasFocus = true)
        bindRoot(unfocused, unfocusedKeyboard, hasFocus = false)

        handler.handle()

        assertEquals(listOf(true), first.clearCalls)
        assertEquals(listOf(true), second.clearCalls)
        assertEquals(emptyList(), unfocused.clearCalls)
        assertEquals(0, sharedKeyboard.showCalls)
        assertEquals(0, unfocusedKeyboard.showCalls)
        assertEquals(1, sharedKeyboard.hideCalls)
        assertEquals(1, unfocusedKeyboard.hideCalls)
        assertFalse(storage.isClearing)
    }

    @Test
    fun `reports a missing focus manager after the last root unbinds`() {
        reporter.failOnError = false
        val binding = bindRoot(RecordingFocusManager(), null, hasFocus = false)
        storage.unregister(binding)

        handler.handle()

        assertEquals(listOf("No focus manager is bound for clear_focus action"), reporter.errors)
    }

    private fun bindRoot(
        focusManager: FocusManager,
        keyboard: SoftwareKeyboardController?,
        hasFocus: Boolean,
    ): RootFocusBindingStorage.Binding {
        val binding = RootFocusBindingStorage.Binding()
        binding.hasFocus = hasFocus
        storage.register(binding, focusManager, keyboard)
        return binding
    }
}

internal class RecordingFocusManager : FocusManager {
    val clearCalls = mutableListOf<Boolean>()

    override fun clearFocus(force: Boolean) {
        clearCalls.add(force)
    }

    override fun moveFocus(focusDirection: FocusDirection): Boolean = error("Unexpected focus move")
}

internal class RecordingKeyboardController : SoftwareKeyboardController {
    var showCalls = 0
        private set
    var hideCalls = 0
        private set

    fun reset() {
        showCalls = 0
        hideCalls = 0
    }

    override fun show() {
        showCalls++
    }

    override fun hide() {
        hideCalls++
    }
}
