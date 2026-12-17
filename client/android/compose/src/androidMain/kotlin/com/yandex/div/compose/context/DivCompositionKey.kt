package com.yandex.div.compose.context

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.model.Div

@Composable
internal inline fun WithDivKey(data: Div, content: @Composable () -> Unit) {
    key(LocalComponent.current.compositionKeyStorage.get(data.value())) { content() }
}
