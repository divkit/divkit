package com.yandex.div.compose.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

@Composable
internal actual fun PlatformPopup(
    positionProvider: PopupPositionProvider,
    onDismissRequest: (() -> Unit)?,
    properties: PopupProperties,
    content: @Composable () -> Unit,
) {
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = remember(properties) {
            PopupProperties(
                focusable = properties.focusable,
                dismissOnBackPress = properties.dismissOnBackPress,
                dismissOnClickOutside = properties.dismissOnClickOutside,
                clippingEnabled = properties.clippingEnabled,
                usePlatformDefaultWidth = properties.usePlatformDefaultWidth,
                // DivKit positions popups in window coordinates that already include system insets.
                usePlatformInsets = false,
            )
        },
        content = content,
    )
}
