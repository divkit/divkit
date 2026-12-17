package com.yandex.div.test.data

import android.net.Uri
import androidx.core.net.toUri
import com.yandex.div.json.expressions.Expression
import com.yandex.div2.DivAction
import com.yandex.div2.DivActionAnimatorStart
import com.yandex.div2.DivActionHaptic
import com.yandex.div2.DivActionSetVariable
import com.yandex.div2.DivActionTyped
import com.yandex.div2.DivAnimationDirection
import com.yandex.div2.DivAnimationInterpolator
import com.yandex.div2.DivCount
import com.yandex.div2.DivDownloadCallbacks
import com.yandex.div2.DivTypedValue
import org.json.JSONObject

public fun action(
    id: String? = null,
    isEnabled: Boolean = true,
    menuItems: List<DivAction.MenuItem>? = null,
    payload: JSONObject? = null,
    typed: DivActionTyped? = null,
    url: String? = null,
    logUrl: String? = null,
    referer: String? = null,
    scopeId: String? = null,
    downloadCallbacks: DivDownloadCallbacks? = null,
): DivAction {
    return DivAction(
        isEnabled = constant(isEnabled),
        downloadCallbacks = downloadCallbacks,
        logId = id?.let { constant(it) },
        logUrl = logUrl?.let { constant(it.toUri()) },
        menuItems = menuItems,
        payload = payload,
        referer = referer?.let { constant(it.toUri()) },
        scopeId = scopeId?.let { constant(it) },
        typed = typed,
        url = url?.let { constant(it.toUri()) }
    )
}

public fun action(
    id: String? = null,
    isEnabled: Boolean = true,
    menuItems: List<DivAction.MenuItem>? = null,
    payload: JSONObject? = null,
    typed: DivActionTyped? = null,
    url: Expression<Uri>,
    logUrl: String? = null,
    referer: String? = null,
    scopeId: String? = null,
    downloadCallbacks: DivDownloadCallbacks? = null,
): DivAction {
    return DivAction(
        isEnabled = constant(isEnabled),
        downloadCallbacks = downloadCallbacks,
        logId = id?.let { constant(it) },
        logUrl = logUrl?.let { constant(it.toUri()) },
        menuItems = menuItems,
        payload = payload,
        referer = referer?.let { constant(it.toUri()) },
        scopeId = scopeId?.let { constant(it) },
        typed = typed,
        url = url
    )
}

public fun animatorStartAction(
    animatorId: String,
    direction: DivAnimationDirection? = null,
    duration: Long? = null,
    endValue: DivTypedValue? = null,
    interpolator: DivAnimationInterpolator? = null,
    repeatCount: DivCount? = null,
    startDelay: Long? = null,
    startValue: DivTypedValue? = null,
): DivActionTyped = DivActionTyped.AnimatorStart(
    DivActionAnimatorStart(
        animatorId = animatorId,
        direction = direction?.let { constant(it) },
        duration = duration?.let { constant(it) },
        endValue = endValue,
        interpolator = interpolator?.let { constant(it) },
        repeatCount = repeatCount,
        startDelay = startDelay?.let { constant(it) },
        startValue = startValue,
    )
)

public fun hapticAction(
    feedback: DivActionHaptic.Feedback = DivActionHaptic.Feedback.LIGHT,
): DivActionTyped {
    return DivActionTyped.Haptic(
        DivActionHaptic(feedback = constant(feedback))
    )
}

public fun setVariableAction(name: String, value: DivTypedValue): DivActionTyped {
    return DivActionTyped.SetVariable(
        DivActionSetVariable(value = value, variableName = constant(name))
    )
}
