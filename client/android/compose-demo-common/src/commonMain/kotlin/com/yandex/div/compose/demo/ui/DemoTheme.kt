package com.yandex.div.compose.demo.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.yandex.div.compose.demo.settings.Theme
import com.yandex.div.compose.demo.settings.isDark

@Composable
internal fun DemoTheme(theme: Theme, content: @Composable () -> Unit) {
    val colors = if (theme.isDark(isSystemInDarkTheme())) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, content = content)
}

// The header and the round button of a scenario take the container color, list items the surface
// container.
private val LightColors = lightColorScheme(
    primary = Color(0xFF5A43E3),
    primaryContainer = Color(0xFFD098D3),
    onPrimaryContainer = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF2F2F2),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB7A9FF),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF4B2B4E),
    onPrimaryContainer = Color.White,
    surface = Color(0xFF121212),
    onSurface = Color.White,
    surfaceContainerLow = Color(0xFF121212),
    surfaceContainer = Color(0xFF2A2A2A),
)
