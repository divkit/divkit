package com.yandex.div.compose.demo.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal interface SettingsStorage {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

internal class SettingsRepository(private val storage: SettingsStorage) {
    private val state = MutableStateFlow(read())

    val settings: StateFlow<DemoSettings> = state.asStateFlow()

    val theme: Flow<Theme> = settings.map { it.theme }.distinctUntilChanged()

    fun update(settings: DemoSettings) {
        state.value = settings
        storage.put(THEME_KEY, settings.theme.id)
        storage.put(RTL_KEY, settings.rtl.toString())
    }

    // A value written by another version of the demo may be unknown: the default is used then.
    private fun read() = DemoSettings(
        theme = Theme.entries.find { it.id == storage.get(THEME_KEY) } ?: Theme.Light,
        rtl = storage.get(RTL_KEY) == true.toString(),
    )
}

private const val THEME_KEY = "theme"
private const val RTL_KEY = "rtl"
