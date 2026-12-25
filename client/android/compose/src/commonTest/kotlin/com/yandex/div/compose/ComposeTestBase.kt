package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.model.DivFunction
import com.yandex.div.model.DivVariable
import com.yandex.div.test.model.data

// Android host tests inherit @RunWith(AndroidJUnit4::class) to run under Robolectric.
expect abstract class ComposeTestBase()

@Composable
internal expect fun rememberTestDivContext(configuration: DivConfiguration): DivContext

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.setContentWithDivContext(
    configuration: DivConfiguration,
    content: @Composable () -> Unit,
) {
    setContent {
        val context = rememberTestDivContext(configuration)
        CompositionLocalProvider(LocalDivContext provides context) {
            content()
        }
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.setDivContent(
    configuration: DivConfiguration,
    data: DivData,
) {
    setContentWithDivContext(configuration) {
        DivView(data)
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.setDivContent(
    configuration: DivConfiguration,
    content: Div,
    functions: List<DivFunction>? = null,
    variables: List<DivVariable>? = null
) {
    setDivContent(
        configuration = configuration,
        data = data(content, functions = functions, variables = variables),
    )
}
