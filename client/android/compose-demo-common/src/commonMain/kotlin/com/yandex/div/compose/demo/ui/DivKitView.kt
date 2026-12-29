package com.yandex.div.compose.demo.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.demo.card.CardState
import com.yandex.div.model.DivData
import com.yandex.div.model.DivSize

/**
 * The place of a DivKit card on a screen: [card] rendered with [divContext], or what is known
 * about its loading.
 */
@Composable
internal fun DivKitView(divContext: DivContext, card: CardState, modifier: Modifier = Modifier) {
    when (card) {
        CardState.Loading -> Text("Loading the card…", modifier.padding(16.dp))
        is CardState.Failed -> Text(
            text = card.message,
            modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            color = MaterialTheme.colorScheme.error,
        )
        is CardState.Loaded -> Card(divContext, card.card, modifier)
    }
}

@Composable
private fun Card(divContext: DivContext, data: DivData, modifier: Modifier) {
    // Declared before the card, so that it is disposed after everything the card disposes itself.
    DisposableEffect(divContext, data) {
        onDispose { divContext.clearViewContext(data) }
    }
    val cardModifier = if (data.fitsAvailableHeight) modifier else modifier.verticalScroll(rememberScrollState())
    CompositionLocalProvider(LocalDivContext provides divContext) { DivView(data, cardModifier) }
}

/**
 * Whether the root of the card takes the height it is given. Any other root is as high as its content
 * and does not scroll it, even if it is a gallery.
 */
private val DivData.fitsAvailableHeight: Boolean
    get() = when (val height = states.firstOrNull()?.div?.value()?.height) {
        is DivSize.MatchParent -> true
        is DivSize.WrapContent -> height.value.constrained != null
        else -> false
    }
