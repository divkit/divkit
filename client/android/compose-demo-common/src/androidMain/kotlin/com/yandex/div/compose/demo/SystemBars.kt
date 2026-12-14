package com.yandex.div.compose.demo

import android.content.res.Configuration
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.yandex.div.compose.demo.settings.Theme
import com.yandex.div.compose.demo.settings.isDark
import kotlinx.coroutines.launch

/**
 * Draws the content of [activity] under its system bars and styles them by the theme of the demo.
 */
class SystemBars(private val activity: ComponentActivity) {

    fun followTheme(dependencies: DemoDependencies) {
        activity.lifecycleScope.launch { dependencies.settingsRepository.theme.collect(::apply) }
    }

    private fun apply(theme: Theme) {
        val dark = theme.isDark(isSystemDark())
        activity.enableEdgeToEdge(
            statusBarStyle = barStyle(dark, darkScrim = Color.TRANSPARENT),
            // Before API 26 the navigation buttons are always light and need a dark background.
            navigationBarStyle = barStyle(dark, darkScrim = NAVIGATION_SCRIM),
        )
    }

    // The activity is recreated when the theme of the system changes.
    private fun isSystemDark(): Boolean {
        val nightMode = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightMode == Configuration.UI_MODE_NIGHT_YES
    }
}

private fun barStyle(dark: Boolean, darkScrim: Int) =
    if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, darkScrim)

private val NAVIGATION_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
