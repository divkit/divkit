package com.yandex.div.compose.views.text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import coil3.compose.LocalPlatformContext
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.NativeGraphicsComposeTestBase
import com.yandex.div.compose.TestImageLoaderConfiguration
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.context.DivViewContext
import com.yandex.div.compose.context.PreparedViewContext
import com.yandex.div.compose.context.RootFunctions
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.DivViewComponent
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.test.model.data

@OptIn(ExperimentalTestApi::class)
abstract class DivTextLayoutTestBase : NativeGraphicsComposeTestBase() {
    protected val imageLoaderConfiguration = TestImageLoaderConfiguration()
    protected val variableController = DivVariableController()

    protected val configuration = divConfiguration {
        imageLoaderConfiguration = this@DivTextLayoutTestBase.imageLoaderConfiguration
        reporter = TestReporter()
        variableController = this@DivTextLayoutTestBase.variableController
    }

    protected fun ComposeUiTest.setContent(content: Div) {
        val card = data(content)
        setContentWithDivContext(configuration) {
            TestDivView(card)
        }
    }

    @Composable
    protected fun TestDivView(data: DivData) {
        val component = LocalDivContext.current.component
        val platformContext = LocalPlatformContext.current
        val prepared = remember(component, data, platformContext) {
            PreparedViewContext(component.viewContextFactory, data) {
                val view = component.viewComponent().build(data, RootFunctions.OnDemand)
                val root = object : DivLocalComponent by view.rootLocalComponent.value {
                    override val imageRequestFactory = imageLoaderConfiguration.createRequestFactory(
                        platformContext,
                        reporter,
                    )
                }
                val testView = object : DivViewComponent by view {
                    override val rootLocalComponent = lazyOf(root)
                }
                DivViewContext(testView)
            }
        }
        DivView(data, Modifier, preparedContext = prepared)
    }
}
