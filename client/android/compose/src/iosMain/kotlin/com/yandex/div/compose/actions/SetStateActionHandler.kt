package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.model.DivActionSetState
import com.yandex.div.runtime.action.DivUntypedAction
import dev.zacsweers.metro.Inject

@Inject
internal actual class SetStateActionHandler(
    private val reporter: DivReporter,
) {
    actual fun handle(context: DivActionHandlingContext, action: DivActionSetState) {
        reportUnsupported()
    }

    actual fun handle(action: DivUntypedAction.SetState) {
        reportUnsupported()
    }

    private fun reportUnsupported() {
        reporter.reportError("Action is not supported on iOS: set_state")
    }
}
