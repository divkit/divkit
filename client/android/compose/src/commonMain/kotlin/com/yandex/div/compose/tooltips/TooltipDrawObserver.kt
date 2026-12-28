package com.yandex.div.compose.tooltips

import androidx.compose.runtime.Composable

internal fun interface TooltipDrawObserver {
    fun observe(onDraw: () -> Unit): () -> Unit
}

@Composable
internal expect fun rememberTooltipDrawObserver(): TooltipDrawObserver
