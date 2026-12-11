package com.yandex.div.compose.demo

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

// Named as a type by the Compose Multiplatform convention for the iOS entry point.
@Suppress("FunctionName")
fun MainViewController(): UIViewController = ComposeUIViewController { MainView() }
