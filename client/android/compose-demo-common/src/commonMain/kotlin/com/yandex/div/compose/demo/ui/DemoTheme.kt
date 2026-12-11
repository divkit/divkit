package com.yandex.div.compose.demo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
internal fun DemoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}

// The header and the round button of a scenario take the container color, list items the surface
// container. The screens are light in any system theme.
private val Colors = lightColorScheme(
    primary = Color(0xFF5A43E3),
    primaryContainer = Color(0xFFD098D3),
    onPrimaryContainer = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF2F2F2),
)
