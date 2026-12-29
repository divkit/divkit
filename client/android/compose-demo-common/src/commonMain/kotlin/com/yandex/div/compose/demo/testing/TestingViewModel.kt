package com.yandex.div.compose.demo.testing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yandex.div.compose.demo.card.CardException
import com.yandex.div.compose.demo.card.CardState
import com.yandex.div.compose.demo.settings.SettingsRepository
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

internal sealed interface TestingViewState {
    data object Loading : TestingViewState

    data class Failed(val message: String) : TestingViewState

    data class Loaded(
        val scenarios: List<TestingScenario>,
        val query: String = "",
        val rtl: Boolean = false,
    ) : TestingViewState {
        /**
         * The scenarios that match [query].
         */
        val found: List<TestingScenario> = scenarios.filter { it.title.contains(query.trim(), ignoreCase = true) }
    }
}

internal class TestingViewModel(
    private val scenarioRepository: ScenarioRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    var state: TestingViewState by mutableStateOf(TestingViewState.Loading)
        private set

    init {
        viewModelScope.launch {
            state = load()
            settingsRepository.settings.collect { settings -> update { copy(rtl = settings.rtl) } }
        }
    }

    fun search(query: String) = update { copy(query = query) }

    /**
     * Loads the card of [scenario]. The card is not kept: a scenario that is opened again starts
     * from its initial state.
     */
    suspend fun loadCard(scenario: TestingScenario): CardState =
        try {
            CardState.Loaded(scenarioRepository.loadCard(scenario))
        } catch (e: CardException) {
            CardState.Failed(e.message.orEmpty())
        }

    private fun update(change: TestingViewState.Loaded.() -> TestingViewState.Loaded) {
        (state as? TestingViewState.Loaded)?.let { state = it.change() }
    }

    @Suppress("TooGenericExceptionCaught") // Any failure to read or parse the index is shown on the screen.
    private suspend fun load(): TestingViewState =
        try {
            TestingViewState.Loaded(scenarioRepository.load())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            TestingViewState.Failed("Failed to load scenarios: ${e.message ?: e}")
        }
}
