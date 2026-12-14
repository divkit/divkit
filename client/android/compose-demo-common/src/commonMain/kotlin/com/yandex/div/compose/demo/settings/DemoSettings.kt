package com.yandex.div.compose.demo.settings

internal enum class Theme(val id: String, val title: String) {
    Light("light", "Light"),
    Dark("dark", "Dark"),
    System("system", "System"),
}

internal fun Theme.isDark(systemDark: Boolean): Boolean = when (this) {
    Theme.Light -> false
    Theme.Dark -> true
    Theme.System -> systemDark
}

internal data class DemoSettings(
    val theme: Theme = Theme.Light,
    val rtl: Boolean = false,
)
