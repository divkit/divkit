package com.yandex.div.compose.demo.playground

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.demo.BackHandler
import com.yandex.div.compose.demo.Section
import com.yandex.div.compose.demo.ui.DivKitView
import com.yandex.div.compose.demo.ui.Screen
import com.yandex.div.compose.demo.ui.ScreenTransition
import kotlinx.coroutines.launch

@Composable
internal fun PlaygroundScreen(viewModel: PlaygroundViewModel, onBack: () -> Unit) {
    val state = viewModel.state

    // Outside the transition: a card that is being closed must not take the next back action.
    if (state.cardShown) BackHandler(viewModel::closeCard)
    ScreenTransition(Unit.takeIf { state.cardShown }) { card ->
        if (card == null) {
            PlaygroundInputScreen(
                input = state.input,
                error = state.inputError,
                onInputChange = viewModel::changeInput,
                onPaste = viewModel::paste,
                onShow = viewModel::showCard,
                onBack = onBack,
            )
        } else {
            PlaygroundCardScreen(state.card, onReload = viewModel::reloadCard, onBack = viewModel::closeCard)
        }
    }
}

@Composable
private fun PlaygroundInputScreen(
    input: String,
    error: String?,
    onInputChange: (String) -> Unit,
    onPaste: (String?) -> Unit,
    onShow: () -> Unit,
    onBack: () -> Unit,
) {
    Screen(Section.Playground.title, onBack = onBack) {
        Column(Modifier.fillMaxSize().padding(20.dp), Arrangement.spacedBy(12.dp)) {
            TextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                placeholder = { Text("Enter link or JSON") },
                supportingText = error?.let { message -> { Text(message) } },
                isError = error != null,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PasteButton(Modifier.weight(1f), onPaste)
                Button(onShow, Modifier.weight(1f)) { Text("Show the result") }
            }
        }
    }
}

@Composable
private fun PasteButton(modifier: Modifier, onPaste: (String?) -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val paste: () -> Unit = { scope.launch { onPaste(clipboard.getClipEntry()?.plainText()) } }
    OutlinedButton(paste, modifier) { Text("Paste") }
}

@Composable
private fun PlaygroundCardScreen(card: CardState, onReload: () -> Unit, onBack: () -> Unit) {
    Screen(
        title = Section.Playground.title,
        onBack = onBack,
        actions = { TextButton(onReload, Modifier.padding(end = 8.dp)) { Text("Reload") } },
    ) {
        when (card) {
            CardState.Loading -> Text("Loading the card…", Modifier.padding(16.dp))
            is CardState.Failed -> Text(
                text = card.message,
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                color = MaterialTheme.colorScheme.error,
            )
            is CardState.Loaded -> DivKitView("Loaded: ${card.card.keys.joinToString()}")
        }
    }
}
