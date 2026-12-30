package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.performTouchInput
import com.yandex.div.compose.internal.DivDebugConfiguration

actual abstract class ComposeTestBase actual constructor()

actual abstract class NativeGraphicsComposeTestBase actual constructor() : ComposeTestBase()

internal actual fun createDivContext(
    configuration: DivConfiguration,
    debugConfiguration: DivDebugConfiguration,
): DivContext = DivContext(configuration, debugConfiguration)

@Composable
internal actual fun rememberDivContext(
    configuration: DivConfiguration,
    debugConfiguration: DivDebugConfiguration,
): DivContext {
    return remember(configuration, debugConfiguration) {
        createDivContext(configuration, debugConfiguration)
    }
}

@OptIn(ExperimentalTestApi::class)
internal actual fun ComposeUiTest.setRestorableContent(
    content: @Composable () -> Unit,
): () -> Unit {
    // StateRestorationTester cannot encode saved state on Skiko yet (CMP-7992).
    val visible = mutableStateOf(true)
    setContent {
        val holder = rememberSaveableStateHolder()
        if (visible.value) holder.SaveableStateProvider("content", content)
    }
    return {
        runOnIdle { visible.value = false }
        runOnIdle { visible.value = true }
        waitForIdle()
    }
}

@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
internal actual fun ComposeUiTest.cancelTouch(node: SemanticsNodeInteraction) {
    // Skiko's cancel() resets the test dispatcher without notifying the scene.
    node.performTouchInput { cancel() }
    (this as SkikoComposeUiTest).scene.cancelPointerInput()
}

@OptIn(ExperimentalTestApi::class)
internal actual fun ComposeUiTest.drawFrame() {
    waitForIdle()
}
