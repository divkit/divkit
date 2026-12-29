package com.yandex.div.compose.focus

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.SoftwareKeyboardController
import com.yandex.div.compose.di.DivViewScope
import dev.zacsweers.metro.Inject

@DivViewScope
@Inject
internal class RootFocusBindingStorage {
    class Binding {
        var hasFocus: Boolean by mutableStateOf(false)
        var focusManager: FocusManager? = null
        var keyboardController: SoftwareKeyboardController? = null
    }

    private val bindings = mutableSetOf<Binding>()
    private val pendingActions = mutableSetOf<() -> Unit>()
    private var wasBound = false
    var isClearing: Boolean = false
        private set

    fun register(
        binding: Binding,
        focusManager: FocusManager,
        keyboardController: SoftwareKeyboardController?,
    ) {
        binding.focusManager = focusManager
        binding.keyboardController = keyboardController
        bindings.add(binding)
        wasBound = true
        val actions = pendingActions.toList()
        pendingActions.clear()
        actions.forEach { it() }
    }

    fun unregister(binding: Binding) {
        bindings.remove(binding)
        binding.focusManager = null
        binding.keyboardController = null
    }

    fun get(): List<Binding> = bindings.toList()

    /**
     * Runs the [clear] action so that the root does not hand the cleared focus back to its first
     * focusable element.
     */
    fun runClearing(clear: () -> Unit) {
        val wasClearing = isClearing
        isClearing = true
        try {
            clear()
        } finally {
            isClearing = wasClearing
        }
    }

    fun runAfterFirstRootBinding(action: () -> Unit) {
        if (wasBound) {
            action()
        } else {
            pendingActions.add(action)
        }
    }
}
