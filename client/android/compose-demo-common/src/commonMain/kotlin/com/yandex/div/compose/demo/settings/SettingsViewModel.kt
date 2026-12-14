package com.yandex.div.compose.demo.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

internal class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {
    var settings by mutableStateOf(repository.settings.value)
        private set

    init {
        viewModelScope.launch { repository.settings.collect { settings = it } }
    }

    fun setTheme(theme: Theme) = repository.update(settings.copy(theme = theme))

    fun setRtl(rtl: Boolean) = repository.update(settings.copy(rtl = rtl))
}
