package com.yandex.div.compose.views.separator

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
internal data class DivSeparatorModel(
    val color: Color,
    val isHorizontal: Boolean
)
