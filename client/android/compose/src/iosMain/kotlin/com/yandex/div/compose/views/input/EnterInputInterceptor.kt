package com.yandex.div.compose.views.input

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.PlatformTextInputInterceptor

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun createEnterInputInterceptor(
    signedDecimal: Boolean,
    onMultilineEnter: (() -> Boolean)?,
): PlatformTextInputInterceptor = PlatformTextInputInterceptor { request, nextHandler ->
    nextHandler.startInputMethod(request)
}
