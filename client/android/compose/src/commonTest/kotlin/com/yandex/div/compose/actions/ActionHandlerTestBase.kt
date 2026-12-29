package com.yandex.div.compose.actions

import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createLocalComponent
import com.yandex.div.model.DivAction

abstract class ActionHandlerTestBase : ComposeTestBase() {
    protected val reporter = TestReporter()
    protected val variableController get() = root.variableController

    internal open val root by lazy {
        createLocalComponent { reporter = this@ActionHandlerTestBase.reporter }
    }

    protected fun handle(action: DivAction) {
        root.actionHandler.handle(
            context = root.actionHandlingContext,
            action = action,
            source = DivActionSource.EXTERNAL,
        )
    }
}
