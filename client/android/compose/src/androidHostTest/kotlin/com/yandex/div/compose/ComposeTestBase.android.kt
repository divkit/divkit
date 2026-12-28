package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.internal.DivDebugConfiguration
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
actual abstract class ComposeTestBase actual constructor()

internal actual fun createDivContext(
    configuration: DivConfiguration,
    debugConfiguration: DivDebugConfiguration,
): DivContext = DivContext(getApplicationContext(), configuration, debugConfiguration)

@Composable
internal actual fun rememberDivContext(
    configuration: DivConfiguration,
    debugConfiguration: DivDebugConfiguration,
): DivContext {
    val context = LocalContext.current
    return remember(context, configuration, debugConfiguration) {
        DivContext(context, configuration, debugConfiguration)
    }
}
