package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.model.DivActionSubmit
import dev.zacsweers.metro.Inject

@DivViewScope
@Inject
internal actual class SubmitActionHandler(
    private val reporter: DivReporter,
) {
    actual fun handle(context: DivActionHandlingContext, action: DivActionSubmit) {
        reporter.reportError("Action is not supported on iOS: submit")
    }
}
