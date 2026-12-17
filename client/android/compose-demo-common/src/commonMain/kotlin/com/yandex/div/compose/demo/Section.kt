package com.yandex.div.compose.demo

/**
 * A part of the demo that is opened from the main menu. The entries go in the order of the menu,
 * [title] is shown both in the menu and in the header of the section.
 */
internal enum class Section(val title: String) {
    Playground("Demo"),
    Testing("Testing"),
    Settings("Settings"),
}
