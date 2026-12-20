package com.yandex.div.compose.focus

import androidx.compose.ui.Modifier
import androidx.compose.ui.node.currentValueOf
import com.yandex.div.compose.di.LocalComponent

private val inputFocusModifier = Modifier.trackInputFocus { node ->
    node.currentValueOf(LocalComponent).inputFocus
}

internal fun Modifier.trackInputFocus(): Modifier = then(inputFocusModifier)
