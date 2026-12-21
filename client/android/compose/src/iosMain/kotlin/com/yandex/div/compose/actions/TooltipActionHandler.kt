package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.model.DivActionHideTooltip
import com.yandex.div.model.DivActionShowTooltip
import com.yandex.div.runtime.action.DivUntypedAction
import dev.zacsweers.metro.Inject

@Inject
internal actual class TooltipActionHandler(
    private val reporter: DivReporter,
) {
    actual fun handle(context: DivActionHandlingContext, action: DivActionShowTooltip) {
        reportUnsupported()
    }

    actual fun handle(context: DivActionHandlingContext, action: DivActionHideTooltip) {
        reportUnsupported()
    }

    actual fun handle(action: DivUntypedAction.ShowTooltip) = reportUnsupported()
    actual fun handle(action: DivUntypedAction.HideTooltip) = reportUnsupported()

    private fun reportUnsupported() {
        reporter.reportError("Tooltip actions are not supported on iOS")
    }
}
