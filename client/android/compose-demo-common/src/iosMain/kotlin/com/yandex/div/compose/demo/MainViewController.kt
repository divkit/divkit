package com.yandex.div.compose.demo

import androidx.compose.ui.window.ComposeUIViewController
import com.yandex.div.compose.demo.settings.Theme
import com.yandex.div.compose.demo.settings.UserDefaultsStorage
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController

/**
 * [onThemeChange] gets whether the theme of the demo is dark, `null` for the theme of the system.
 * The host applies it to what it draws itself: the status bar does not reliably follow a style
 * that is overridden on the window.
 */
@Suppress("FunctionName") // The Compose Multiplatform convention for the iOS entry point.
fun MainViewController(onThemeChange: (dark: Boolean?) -> Unit): UIViewController {
    val dependencies = DemoDependencies(UserDefaultsStorage(NSUserDefaults.standardUserDefaults))
    // Never cancelled: the controller is created once and lives as long as the process.
    MainScope().launch {
        dependencies.settingsRepository.theme.collect { theme ->
            onThemeChange(
                when (theme) {
                    Theme.Light -> false
                    Theme.Dark -> true
                    Theme.System -> null
                }
            )
        }
    }
    return ComposeUIViewController { MainView(dependencies) }
}
