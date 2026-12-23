package com.yandex.div.compose.tooltips

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

@Composable
internal actual fun PlatformTooltipPopup(
    positionProvider: PopupPositionProvider,
    isModal: Boolean,
    closeByTapOutside: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(
            focusable = isModal,
            dismissOnBackPress = true,
            dismissOnClickOutside = closeByTapOutside || isModal,
            clippingEnabled = false,
            // Tooltip anchors are already measured in window coordinates.
            usePlatformInsets = false,
        ),
        content = content,
    )
}
