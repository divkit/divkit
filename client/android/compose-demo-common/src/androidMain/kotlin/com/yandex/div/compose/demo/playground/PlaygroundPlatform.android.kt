package com.yandex.div.compose.demo.playground

import androidx.compose.ui.platform.ClipEntry

internal actual fun ClipEntry.plainText(): String? =
    clipData.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
