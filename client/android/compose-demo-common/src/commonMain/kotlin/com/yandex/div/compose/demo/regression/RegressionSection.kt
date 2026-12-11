package com.yandex.div.compose.demo.regression

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.demo.BackHandler
import com.yandex.div.compose.demo.Section
import com.yandex.div.compose.demo.ui.Screen
import com.yandex.div.compose.demo.ui.ScreenTransition
import kotlin.coroutines.cancellation.CancellationException

@Composable
internal fun RegressionSection(onClose: () -> Unit) {
    val catalog by produceState<Catalog>(Catalog.Loading) { value = loadCatalog() }
    // The list state is kept here, so that the list is restored when the user returns from a scenario.
    var openedPosition by rememberSaveable { mutableStateOf<Int?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    when (val current = catalog) {
        Catalog.Loading -> Message("Loading scenarios…", Color.Unspecified, onClose)
        is Catalog.Failed -> Message(current.message, MaterialTheme.colorScheme.error, onClose)
        is Catalog.Loaded -> {
            // Outside the transition: a scenario that is being closed must not take the next back action.
            if (openedPosition != null) BackHandler { openedPosition = null }
            ScreenTransition(openedPosition?.let(current.scenarios::getOrNull)) { opened ->
                if (opened == null) {
                    ScenarioListScreen(
                        scenarios = current.scenarios,
                        query = query,
                        onQueryChange = { query = it },
                        listState = listState,
                        onOpen = { openedPosition = current.scenarios.indexOf(it) },
                        onBack = onClose,
                    )
                } else {
                    ScenarioScreen(opened, onBack = { openedPosition = null })
                }
            }
        }
    }
}

@Composable
private fun Message(text: String, color: Color, onBack: () -> Unit) {
    Screen(Section.Regression.title, onBack = onBack) {
        Text(text, Modifier.padding(20.dp), color)
    }
}

private sealed interface Catalog {
    data object Loading : Catalog
    data class Loaded(val scenarios: List<RegressionScenario>) : Catalog
    data class Failed(val message: String) : Catalog
}

@Suppress("TooGenericExceptionCaught") // Any failure to read or parse the index is shown on the screen.
private suspend fun loadCatalog(): Catalog =
    try {
        Catalog.Loaded(loadBundledScenarios())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Catalog.Failed("Failed to load scenarios: ${e.message ?: e}")
    }
