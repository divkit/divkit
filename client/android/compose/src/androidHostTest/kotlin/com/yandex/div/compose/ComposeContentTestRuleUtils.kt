package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.model.DivData
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data

fun ComposeContentTestRule.setContentWithDivContext(
    configuration: DivConfiguration,
    debugConfiguration: DivDebugConfiguration = DivDebugConfiguration.Default,
    content: @Composable () -> Unit
) {
    setContent {
        val divContext = DivContext(
            baseContext = LocalContext.current,
            configuration = configuration,
            debugConfiguration = debugConfiguration
        )
        val viewContext = divContext.getViewContext(data(content = container()))
        CompositionLocalProvider(
            LocalDivContext provides divContext,
            LocalDivViewContext provides viewContext,
            LocalComponent provides viewContext.rootLocalComponent,
        ) {
            content()
        }
    }
}

fun ComposeContentTestRule.setContent(
    configuration: DivConfiguration,
    debugConfiguration: DivDebugConfiguration = DivDebugConfiguration.Default,
    data: DivData
) {
    setContentWithDivContext(
        configuration = configuration,
        debugConfiguration = debugConfiguration
    ) {
        DivView(data = data)
    }
}
