package com.yandex.div.compose

import com.yandex.div.compose.context.DivViewContext
import com.yandex.div.compose.context.PreparedViewContext
import com.yandex.div.model.DivData

internal fun DivContext.getViewContext(
    data: DivData,
    prepared: PreparedViewContext? = null,
): DivViewContext {
    return component.viewContextFactory.getOrCreate(data, prepared)
}
