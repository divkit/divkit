package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.model.DivActionDownload
import com.yandex.div.model.DivDownloadCallbacks
import com.yandex.div.runtime.action.DivUntypedAction
import dev.zacsweers.metro.Inject

@Inject
internal actual class DownloadActionHandler(
    private val reporter: DivReporter,
) {
    actual fun handle(
        context: DivActionHandlingContext,
        action: DivActionDownload,
    ) = reportUnsupported()

    actual fun handle(
        context: DivActionHandlingContext,
        action: DivUntypedAction.Download,
        callbacks: DivDownloadCallbacks?,
    ) = reportUnsupported()

    private fun reportUnsupported() {
        reporter.reportError("Action is not supported on iOS: download")
    }
}
