package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.runtime.variable.DivVariableController

@OptIn(ExperimentalTestApi::class)
abstract class LocalComponentTestBase : ComposeTestBase() {
    protected val reporter = TestReporter()
    protected val variableController = DivVariableController()

    internal val localComponent by lazy {
        createLocalComponent {
            reporter = this@LocalComponentTestBase.reporter
            variableController = this@LocalComponentTestBase.variableController
        }
    }

    protected fun ComposeUiTest.setContentWithLocalComponent(content: @Composable () -> Unit) {
        setContent {
            CompositionLocalProvider(LocalComponent provides localComponent, content = content)
        }
    }
}
