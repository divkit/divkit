package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.StateRestorationTester
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.core.view.drawToBitmap
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.internal.DivDebugConfiguration
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
actual abstract class ComposeTestBase actual constructor()

@GraphicsMode(GraphicsMode.Mode.NATIVE)
actual abstract class NativeGraphicsComposeTestBase actual constructor() : ComposeTestBase()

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

@OptIn(ExperimentalTestApi::class)
internal actual fun ComposeUiTest.setRestorableContent(
    content: @Composable () -> Unit,
): () -> Unit {
    val tester = StateRestorationTester(this)
    tester.setContent(content)
    return tester::emulateSaveAndRestore
}

@OptIn(ExperimentalTestApi::class)
internal actual fun ComposeUiTest.cancelTouch(node: SemanticsNodeInteraction) {
    node.performTouchInput { cancel() }
}

@OptIn(ExperimentalTestApi::class)
internal actual fun ComposeUiTest.drawFrame() {
    val view = (onRoot().fetchSemanticsNode().root as ViewRootForTest).view
    runOnIdle { view.drawToBitmap().recycle() }
    waitForIdle()
}
