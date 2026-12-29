package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.focus.RootFocusBindingStorage
import dev.zacsweers.metro.Inject

@DivViewScope
@Inject
internal class ClearFocusActionHandler(
    private val bindingStorage: RootFocusBindingStorage,
    private val reporter: DivReporter,
) {
    fun handle() {
        bindingStorage.runAfterFirstRootBinding(::clearFocus)
    }

    private fun clearFocus() {
        val activeBindings = bindingStorage.get()
        if (activeBindings.isEmpty()) {
            reporter.reportError("No focus manager is bound for clear_focus action")
            return
        }

        bindingStorage.runClearing {
            activeBindings.filter { it.hasFocus }.mapNotNull { it.focusManager }.toSet()
                .forEach { it.clearFocus(force = true) }
        }
        activeBindings.mapNotNull { it.keyboardController }.toSet().forEach { it.hide() }
    }
}
