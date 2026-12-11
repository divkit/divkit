package com.yandex.div.compose.demo

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi

// The system back action of iOS is the swipe from the edge of the screen. This handler receives it
// without a new dependency; its replacement lives in the navigation event library.
@OptIn(ExperimentalComposeUiApi::class)
@Suppress("DEPRECATION")
@Composable
internal actual fun BackHandler(onBack: () -> Unit) {
    androidx.compose.ui.backhandler.BackHandler(onBack = onBack)
}
