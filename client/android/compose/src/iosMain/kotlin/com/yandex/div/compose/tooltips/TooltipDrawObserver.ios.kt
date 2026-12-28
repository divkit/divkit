package com.yandex.div.compose.tooltips

import androidx.compose.runtime.Composable

private val noOpTooltipDrawObserver = TooltipDrawObserver { {} }

@Composable
internal actual fun rememberTooltipDrawObserver(): TooltipDrawObserver = noOpTooltipDrawObserver
