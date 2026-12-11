package com.yandex.div.compose.demo

import androidx.compose.runtime.Composable

@Composable
internal expect fun BackHandler(onBack: () -> Unit)
