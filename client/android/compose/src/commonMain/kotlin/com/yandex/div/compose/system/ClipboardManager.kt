package com.yandex.div.compose.system

import com.yandex.div.compose.di.DivContextScope
import com.yandex.div.core.type.Url

@DivContextScope
internal expect class ClipboardManager {
    fun putText(text: String)
    fun putUrl(url: Url)
}
