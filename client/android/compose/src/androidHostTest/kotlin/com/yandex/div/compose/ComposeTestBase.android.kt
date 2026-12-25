package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
actual abstract class ComposeTestBase actual constructor()

@Composable
internal actual fun rememberTestDivContext(configuration: DivConfiguration): DivContext {
    val context = LocalContext.current
    return remember(context, configuration) { DivContext(context, configuration) }
}
