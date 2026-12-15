package com.yandex.div.test.model

import com.yandex.div.core.type.Url
import com.yandex.div.model.DivActionTyped
import com.yandex.div.model.DivDisappearAction
import com.yandex.div.model.DivVisibilityAction

public fun visibilityAction(
    delayMs: Long = 800,
    id: String? = null,
    isEnabled: Boolean = true,
    limit: Int = 1,
    percentage: Int = 50,
    typed: DivActionTyped? = null,
    url: String? = null,
    referer: String? = null,
): DivVisibilityAction {
    return DivVisibilityAction(
        isEnabled = constant(isEnabled),
        logId = id?.let { constant(it) },
        logLimit = constant(limit.toLong()),
        referer = referer?.let { constant(Url.createUnchecked(it)) },
        typed = typed,
        url = url?.let { constant(Url.createUnchecked(it)) },
        visibilityDuration = constant(delayMs),
        visibilityPercentage = constant(percentage.toLong())
    )
}

public fun disappearAction(
    delayMs: Long = 800,
    id: String? = null,
    isEnabled: Boolean = true,
    limit: Int = 1,
    percentage: Int = 0,
    typed: DivActionTyped? = null,
    url: String? = null,
    referer: String? = null,
): DivDisappearAction {
    return DivDisappearAction(
        disappearDuration = constant(delayMs),
        isEnabled = constant(isEnabled),
        logId = id?.let { constant(it) },
        logLimit = constant(limit.toLong()),
        referer = referer?.let { constant(Url.createUnchecked(it)) },
        typed = typed,
        url = url?.let { constant(Url.createUnchecked(it)) },
        visibilityPercentage = constant(percentage.toLong())
    )
}
