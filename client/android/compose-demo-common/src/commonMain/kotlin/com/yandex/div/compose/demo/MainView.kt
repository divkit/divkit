package com.yandex.div.compose.demo

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yandex.div.compose.demo.playground.PlaygroundScreen
import com.yandex.div.compose.demo.playground.PlaygroundViewModel
import com.yandex.div.compose.demo.settings.SettingsScreen
import com.yandex.div.compose.demo.settings.SettingsViewModel
import com.yandex.div.compose.demo.testing.TestingScreen
import com.yandex.div.compose.demo.testing.TestingViewModel
import com.yandex.div.compose.demo.ui.DemoTheme
import com.yandex.div.compose.demo.ui.ListItem
import com.yandex.div.compose.demo.ui.Screen
import com.yandex.div.compose.demo.ui.ScreenTransition

@Composable
fun MainView(dependencies: DemoDependencies, modifier: Modifier = Modifier) {
    val settingsViewModel = viewModel { SettingsViewModel(dependencies.settingsRepository) }
    val divContext = rememberDivContext(dependencies.divConfiguration)
    var opened by rememberSaveable { mutableStateOf<Section?>(null) }
    val close = { opened = null }

    DemoTheme(settingsViewModel.settings.theme) {
        // Outside the transition: a section that is being closed must not take the next back action.
        if (opened != null) BackHandler(close)
        ScreenTransition(opened, modifier.fillMaxSize()) { section ->
            when (section) {
                null -> MenuScreen(onOpen = { opened = it })
                Section.Playground -> PlaygroundScreen(
                    viewModel = viewModel { PlaygroundViewModel(dependencies.cardRepository::load) },
                    divContext = divContext,
                    onBack = close,
                )
                Section.Testing -> TestingScreen(
                    viewModel = viewModel {
                        TestingViewModel(dependencies.scenarioRepository, dependencies.settingsRepository)
                    },
                    divContext = divContext,
                    onBack = close,
                )
                Section.Settings -> SettingsScreen(settingsViewModel, onBack = close)
            }
        }
    }
}

@Composable
private fun MenuScreen(onOpen: (Section) -> Unit) {
    Screen("DivKit") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 10.dp)) {
            Section.entries.forEach { section -> ListItem(section.title) { onOpen(section) } }
        }
    }
}
