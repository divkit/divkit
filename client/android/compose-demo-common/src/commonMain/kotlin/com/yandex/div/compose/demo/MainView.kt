package com.yandex.div.compose.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** The whole demo. For now it is an empty shell: the hosts show it, DivKit cards are not rendered yet. */
@Composable
fun MainView(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(Color.White).safeDrawingPadding(), Alignment.Center) {
        BasicText("DivKit Compose demo")
    }
}
