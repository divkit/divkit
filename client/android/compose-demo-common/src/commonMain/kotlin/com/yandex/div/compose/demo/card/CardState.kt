package com.yandex.div.compose.demo.card

import com.yandex.div.model.DivData

/**
 * What is shown in place of a card.
 */
internal sealed interface CardState {
    data object Loading : CardState

    data class Loaded(val card: DivData) : CardState

    data class Failed(val message: String) : CardState
}
