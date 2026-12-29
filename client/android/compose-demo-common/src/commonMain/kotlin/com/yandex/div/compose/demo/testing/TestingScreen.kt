package com.yandex.div.compose.demo.testing

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.demo.BackHandler
import com.yandex.div.compose.demo.Section
import com.yandex.div.compose.demo.ui.Screen
import com.yandex.div.compose.demo.ui.ScreenTransition

@Composable
internal fun TestingScreen(viewModel: TestingViewModel, divContext: DivContext, onBack: () -> Unit) {
    // The opened scenario and the position of the list belong to the navigation and are kept here,
    // so that the list is restored when the user returns from a scenario.
    var openedPosition by rememberSaveable { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()

    when (val state = viewModel.state) {
        TestingViewState.Loading -> Message("Loading scenarios…", Color.Unspecified, onBack)
        is TestingViewState.Failed -> Message(state.message, MaterialTheme.colorScheme.error, onBack)
        is TestingViewState.Loaded -> {
            // Outside the transition: a scenario that is being closed must not take the next back action.
            if (openedPosition != null) BackHandler { openedPosition = null }
            ScreenTransition(openedPosition?.let(state.scenarios::getOrNull)) { opened ->
                if (opened == null) {
                    ScenarioListScreen(
                        scenarios = state.found,
                        query = state.query,
                        onQueryChange = viewModel::search,
                        listState = listState,
                        onOpen = { openedPosition = state.scenarios.indexOf(it) },
                        onBack = onBack,
                    )
                } else {
                    ScenarioScreen(
                        scenario = opened,
                        rtl = state.rtl,
                        divContext = divContext,
                        loadCard = viewModel::loadCard,
                        onBack = { openedPosition = null },
                    )
                }
            }
        }
    }
}

@Composable
private fun Message(text: String, color: Color, onBack: () -> Unit) {
    Screen(Section.Testing.title, onBack = onBack) {
        Text(text, Modifier.padding(20.dp), color)
    }
}
