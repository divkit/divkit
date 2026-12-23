package com.yandex.div.compose.tooltips

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.PopupPositionProvider

@Composable
internal expect fun PlatformTooltipPopup(
    positionProvider: PopupPositionProvider,
    isModal: Boolean,
    closeByTapOutside: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
)
