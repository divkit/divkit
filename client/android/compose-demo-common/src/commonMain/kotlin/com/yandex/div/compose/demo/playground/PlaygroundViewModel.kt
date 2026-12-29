package com.yandex.div.compose.demo.playground

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yandex.div.compose.demo.card.CardException
import com.yandex.div.compose.demo.card.CardSource
import com.yandex.div.compose.demo.card.CardState
import com.yandex.div.compose.demo.card.parseCardSource
import com.yandex.div.model.DivData
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal data class PlaygroundViewState(
    val input: String = "",
    val inputError: String? = null,
    val cardShown: Boolean = false,
    /**
     * The card of the input the screen of the card was opened with. It is kept after the screen
     * is closed, so that the screen does not change while it goes away.
     */
    val card: CardState = CardState.Loading,
)

internal class PlaygroundViewModel(private val loadCard: suspend (CardSource) -> DivData) : ViewModel() {
    var state by mutableStateOf(PlaygroundViewState())
        private set

    private var loading: Job? = null

    fun changeInput(input: String) {
        state = state.copy(input = input, inputError = null)
    }

    /**
     * [text] is the text of the clipboard, if it has any.
     */
    fun paste(text: String?) {
        if (text.isNullOrEmpty()) state = state.copy(inputError = EMPTY_CLIPBOARD_ERROR) else changeInput(text)
    }

    fun showCard() {
        val source = parseCardSource(state.input)
        if (source == null) {
            state = state.copy(inputError = INCORRECT_INPUT_ERROR)
        } else {
            state = state.copy(cardShown = true)
            load(source)
        }
    }

    fun reloadCard() {
        parseCardSource(state.input)?.let(::load)
    }

    fun closeCard() {
        loading?.cancel()
        state = state.copy(cardShown = false)
    }

    private fun load(source: CardSource) {
        loading?.cancel()
        state = state.copy(card = CardState.Loading)
        loading = viewModelScope.launch {
            val card = try {
                CardState.Loaded(loadCard(source))
            } catch (e: CardException) {
                CardState.Failed(e.message.orEmpty())
            }
            // A cancelled load can still end with a failure: the parsing of a card is not interrupted.
            ensureActive()
            state = state.copy(card = card)
        }
    }
}

private const val EMPTY_CLIPBOARD_ERROR = "Clipboard is empty"
private const val INCORRECT_INPUT_ERROR = "Incorrect URL or JSON"
