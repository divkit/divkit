package com.yandex.div.compose

import com.yandex.div.compose.di.DivContextComponent

public actual class DivContext private actual constructor(
    internal actual val component: DivContextComponent
)
