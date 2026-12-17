package com.yandex.div.compose.views.separator

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yandex.div.model.DivSeparator

@Composable
internal fun DivSeparatorView(
    modifier: Modifier,
    data: DivSeparator,
) {
    DivSeparatorLayout(
        modifier = modifier,
        model = data.observedModel(),
    )
}
