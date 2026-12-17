package com.yandex.div.compose.views.input

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.model.DivInput

internal fun KeyEvent.isEnterDown(): Boolean {
    return type == KeyEventType.KeyDown && (key == Key.Enter || key == Key.NumPadEnter)
}

internal fun keyboardOptions(
    keyboardType: DivInput.KeyboardType,
    enterKeyType: DivInput.EnterKeyType,
    autocapitalization: DivInput.Autocapitalization,
): KeyboardOptions {
    val type = when (keyboardType) {
        DivInput.KeyboardType.NUMBER -> KeyboardType.Number
        DivInput.KeyboardType.EMAIL -> KeyboardType.Email
        DivInput.KeyboardType.URI -> KeyboardType.Uri
        DivInput.KeyboardType.PHONE -> KeyboardType.Phone
        DivInput.KeyboardType.PASSWORD -> KeyboardType.Password
        DivInput.KeyboardType.MULTI_LINE_TEXT, DivInput.KeyboardType.SINGLE_LINE_TEXT -> KeyboardType.Text
    }

    val action = when (enterKeyType) {
        DivInput.EnterKeyType.SEND -> ImeAction.Send
        DivInput.EnterKeyType.DONE -> ImeAction.Done
        DivInput.EnterKeyType.SEARCH -> ImeAction.Search
        DivInput.EnterKeyType.GO -> ImeAction.Go
        DivInput.EnterKeyType.DEFAULT -> ImeAction.Default
    }

    val capitalization = when (autocapitalization) {
        DivInput.Autocapitalization.SENTENCES -> KeyboardCapitalization.Sentences
        DivInput.Autocapitalization.WORDS -> KeyboardCapitalization.Words
        DivInput.Autocapitalization.ALL_CHARACTERS -> KeyboardCapitalization.Characters
        DivInput.Autocapitalization.AUTO,
        DivInput.Autocapitalization.NONE -> KeyboardCapitalization.None
    }

    return KeyboardOptions(
        keyboardType = type,
        imeAction = action,
        capitalization = capitalization,
    )
}

@Composable
internal fun rememberRegex(pattern: String): Regex? {
    val reporter = LocalComponent.current.reporter

    return remember(pattern) {
        runCatching { Regex(pattern) }
            .onFailure { reporter.reportError("Invalid regex pattern '$pattern'") }
            .getOrNull()
    }
}
