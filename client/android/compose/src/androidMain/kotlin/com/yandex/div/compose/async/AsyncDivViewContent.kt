package com.yandex.div.compose.async

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yandex.div.compose.DivView

@Composable
internal fun AsyncDivViewContent(
    state: BindingState,
    modifier: Modifier,
    placeholder: (@Composable () -> Unit)?,
    onRootApplied: (() -> Unit)?,
) {
    val data = state.data
    if (data == null) {
        placeholder?.invoke()
        return
    }

    DivView(data, modifier, state.preparedContext, onRootApplied)
}
