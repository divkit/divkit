package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.model.DivFunction
import com.yandex.div.model.DivVariable
import com.yandex.div.test.model.data
import com.yandex.div.test.model.text

// Android host tests inherit @RunWith(AndroidJUnit4::class) to run under Robolectric.
expect abstract class ComposeTestBase()

expect abstract class NativeGraphicsComposeTestBase() : ComposeTestBase

internal expect fun createDivContext(
    configuration: DivConfiguration,
    debugConfiguration: DivDebugConfiguration = DivDebugConfiguration.Default,
): DivContext

internal fun createLocalComponent(
    content: Div = text(text = "Root"),
    configure: DivConfiguration.Builder.() -> Unit = {},
): DivLocalComponent {
    val context = createDivContext(divConfiguration(configure))
    return context.getViewContext(data(content)).rootLocalComponent
}

@Composable
internal expect fun rememberDivContext(
    configuration: DivConfiguration,
    debugConfiguration: DivDebugConfiguration = DivDebugConfiguration.Default,
): DivContext

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.setContentWithDivContext(
    configuration: DivConfiguration,
    debugConfiguration: DivDebugConfiguration = DivDebugConfiguration.Default,
    content: @Composable () -> Unit,
) {
    setContent {
        val context = rememberDivContext(configuration, debugConfiguration)
        CompositionLocalProvider(LocalDivContext provides context) {
            content()
        }
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.setDivContent(divContext: DivContext, data: DivData) {
    setContent {
        CompositionLocalProvider(LocalDivContext provides divContext) {
            DivView(data)
        }
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.setDivContent(
    configuration: DivConfiguration,
    data: DivData,
    debugConfiguration: DivDebugConfiguration = DivDebugConfiguration.Default,
) {
    setContentWithDivContext(configuration, debugConfiguration) {
        DivView(data)
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.setDivContent(
    configuration: DivConfiguration,
    content: Div,
    functions: List<DivFunction>? = null,
    variables: List<DivVariable>? = null,
    debugConfiguration: DivDebugConfiguration = DivDebugConfiguration.Default,
) {
    setDivContent(
        configuration = configuration,
        data = data(content, functions = functions, variables = variables),
        debugConfiguration = debugConfiguration,
    )
}

@OptIn(ExperimentalTestApi::class)
internal expect fun ComposeUiTest.setRestorableContent(
    content: @Composable () -> Unit,
): () -> Unit

@OptIn(ExperimentalTestApi::class)
internal expect fun ComposeUiTest.cancelTouch(node: SemanticsNodeInteraction)

@OptIn(ExperimentalTestApi::class)
internal expect fun ComposeUiTest.drawFrame()
