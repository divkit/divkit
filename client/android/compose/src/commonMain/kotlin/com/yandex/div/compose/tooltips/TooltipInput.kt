package com.yandex.div.compose.tooltips

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

internal fun interface TooltipInput {
    fun applyTo(modifier: Modifier, onTap: () -> Unit): Modifier
}

internal val defaultTooltipInput = TooltipInput { modifier, onTap ->
    modifier.pointerInput(onTap) {
        detectTapGestures(onTap = { onTap() })
    }
}

internal val LocalTooltipInput = staticCompositionLocalOf { defaultTooltipInput }

@Composable
internal expect fun rememberTooltipInput(isModal: Boolean): TooltipInput

@Composable
internal fun Modifier.tooltipInput(onTap: () -> Unit = {}): Modifier =
    LocalTooltipInput.current.applyTo(this, onTap)
