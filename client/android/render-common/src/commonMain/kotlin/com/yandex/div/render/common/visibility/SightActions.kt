package com.yandex.div.render.common.visibility

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.DivBase

@InternalApi
public val DivBase.hasSightActions: Boolean
    get() = hasSightActions(visibilityAction != null, visibilityActions, disappearActions)

@InternalApi
public fun hasSightActions(
    hasVisibilityAction: Boolean,
    visibilityActions: List<*>?,
    disappearActions: List<*>?,
): Boolean {
    return hasVisibilityAction || !visibilityActions.isNullOrEmpty() || !disappearActions.isNullOrEmpty()
}
