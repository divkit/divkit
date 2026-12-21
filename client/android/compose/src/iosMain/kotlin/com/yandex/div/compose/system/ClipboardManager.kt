package com.yandex.div.compose.system

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.di.DivContextScope
import com.yandex.div.core.type.Url
import dev.zacsweers.metro.Inject

@DivContextScope
@Inject
internal actual class ClipboardManager(
    private val reporter: DivReporter,
) {
    actual fun putText(text: String) {
        reporter.reportError("ClipboardManager is not implemented on iOS")
    }

    actual fun putUrl(url: Url) {
        reporter.reportError("ClipboardManager is not implemented on iOS")
    }
}
