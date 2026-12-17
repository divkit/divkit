package com.yandex.div.test.data

import androidx.core.net.toUri
import com.yandex.div2.DivActionTyped
import com.yandex.div2.DivDisappearAction
import com.yandex.div2.DivVisibilityAction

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
        referer = referer?.let { constant(it.toUri()) },
        typed = typed,
        url = url?.let { constant(it.toUri()) },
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
        referer = referer?.let { constant(it.toUri()) },
        typed = typed,
        url = url?.let { constant(it.toUri()) },
        visibilityPercentage = constant(percentage.toLong())
    )
}
