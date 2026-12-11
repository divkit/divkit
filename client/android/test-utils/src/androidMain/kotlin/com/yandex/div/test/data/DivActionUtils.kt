package com.yandex.div.test.data

import android.net.Uri
import androidx.core.net.toUri
import com.yandex.div.json.expressions.Expression
import com.yandex.div2.ContentText
import com.yandex.div2.ContentUrl
import com.yandex.div2.DivAction
import com.yandex.div2.DivActionArrayInsertValue
import com.yandex.div2.DivActionArrayRemoveValue
import com.yandex.div2.DivActionArraySetValue
import com.yandex.div2.DivActionAnimatorStart
import com.yandex.div2.DivActionAnimatorStop
import com.yandex.div2.DivActionClearFocus
import com.yandex.div2.DivActionCopyToClipboard
import com.yandex.div2.DivActionCopyToClipboardContent
import com.yandex.div2.DivActionCustom
import com.yandex.div2.DivActionDictSetValue
import com.yandex.div2.DivActionDownload
import com.yandex.div2.DivActionFocusElement
import com.yandex.div2.DivActionHaptic
import com.yandex.div2.DivActionHideTooltip
import com.yandex.div2.DivActionScrollBy
import com.yandex.div2.DivActionScrollDestination
import com.yandex.div2.DivActionScrollTo
import com.yandex.div2.DivActionSetCursorPosition
import com.yandex.div2.DivActionSetState
import com.yandex.div2.DivActionSetStoredValue
import com.yandex.div2.DivActionSetVariable
import com.yandex.div2.DivActionShowTooltip
import com.yandex.div2.DivActionSubmit
import com.yandex.div2.DivActionTimer
import com.yandex.div2.DivActionTyped
import com.yandex.div2.DivActionUpdateStructure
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

public fun arrayInsertValueAction(
    name: String,
    index: Long? = null,
    value: DivTypedValue
): DivActionTyped {
    return DivActionTyped.ArrayInsertValue(
        DivActionArrayInsertValue(
            index = index?.let { constant(it) },
            value = value,
            variableName = constant(name)
        )
    )
}

public fun arrayRemoveValueAction(
    name: String,
    index: Long
): DivActionTyped {
    return DivActionTyped.ArrayRemoveValue(
        DivActionArrayRemoveValue(
            index = constant(index),
            variableName = constant(name)
        )
    )
}

public fun arraySetValueAction(
    name: String,
    index: Long,
    value: DivTypedValue
): DivActionTyped {
    return DivActionTyped.ArraySetValue(
        DivActionArraySetValue(
            index = constant(index),
            value = value,
            variableName = constant(name)
        )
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

public fun animatorStopAction(animatorId: String): DivActionTyped =
    DivActionTyped.AnimatorStop(DivActionAnimatorStop(animatorId))

public fun clearFocusAction(): DivActionTyped = DivActionTyped.ClearFocus(DivActionClearFocus())

public fun copyTextToClipboardAction(value: String): DivActionTyped =
    copyTextToClipboardAction(constant(value))

public fun copyTextToClipboardAction(value: Expression<String>): DivActionTyped =
    DivActionTyped.CopyToClipboard(
        DivActionCopyToClipboard(
            content = DivActionCopyToClipboardContent.ContentTextCase(ContentText(value = value))
        )
    )

public fun copyUrlToClipboardAction(value: Expression<Uri>): DivActionTyped =
    DivActionTyped.CopyToClipboard(
        DivActionCopyToClipboard(
            content = DivActionCopyToClipboardContent.ContentUrlCase(ContentUrl(value = value))
        )
    )

public fun customAction(): DivActionTyped = DivActionTyped.Custom(DivActionCustom())

public fun downloadAction(
    url: String,
    onSuccessActions: List<DivAction>? = null,
    onFailActions: List<DivAction>? = null
): DivActionTyped = DivActionTyped.Download(
    DivActionDownload(
        url = constant(url.toUri()),
        onSuccessActions = onSuccessActions,
        onFailActions = onFailActions
    )
)

public fun dictSetValueAction(
    name: String,
    key: String,
    value: DivTypedValue? = null
): DivActionTyped {
    return DivActionTyped.DictSetValue(
        DivActionDictSetValue(
            key = constant(key),
            value = value,
            variableName = constant(name)
        )
    )
}

public fun focusElementAction(id: String): DivActionTyped = focusElementAction(constant(id))

public fun focusElementAction(id: Expression<String>): DivActionTyped {
    return DivActionTyped.FocusElement(
        DivActionFocusElement(elementId = id)
    )
}

public fun hapticAction(
    feedback: DivActionHaptic.Feedback = DivActionHaptic.Feedback.LIGHT,
): DivActionTyped {
    return DivActionTyped.Haptic(
        DivActionHaptic(feedback = constant(feedback))
    )
}

public fun hideTooltipAction(id: String): DivActionTyped {
    return DivActionTyped.HideTooltip(
        DivActionHideTooltip(id = constant(id))
    )
}

public fun setCursorPositionAction(id: String, start: Long, end: Long? = null): DivActionTyped =
    setCursorPositionAction(constant(id), constant(start), end?.let(::constant))

public fun setCursorPositionAction(
    id: Expression<String>,
    start: Expression<Long>,
    end: Expression<Long>? = null,
): DivActionTyped {
    return DivActionTyped.SetCursorPosition(
        DivActionSetCursorPosition(
            id = id,
            position = DivActionSetCursorPosition.Position(start = start, end = end),
        )
    )
}

public fun setStateAction(
    stateId: Expression<String>,
    temporary: Boolean = true,
): DivActionTyped {
    return DivActionTyped.SetState(
        DivActionSetState(
            stateId = stateId,
            temporary = constant(temporary),
        )
    )
}

public fun setStateAction(stateId: String, temporary: Boolean = true): DivActionTyped =
    setStateAction(stateId = constant(stateId), temporary = temporary)

public fun setStoredValueAction(
    lifetime: Long,
    name: String,
    scope: DivActionSetStoredValue.Scope? = null,
    value: DivTypedValue
): DivActionTyped {
    return DivActionTyped.SetStoredValue(
        DivActionSetStoredValue(
            lifetime = constant(lifetime),
            name = constant(name),
            scope = scope?.let { constant(scope) },
            value = value
        )
    )
}

public fun setVariableAction(name: String, value: DivTypedValue): DivActionTyped {
    return DivActionTyped.SetVariable(
        DivActionSetVariable(value = value, variableName = constant(name))
    )
}

public fun showTooltipAction(id: String, multiple: Boolean? = null): DivActionTyped {
    return DivActionTyped.ShowTooltip(
        DivActionShowTooltip(id = constant(id), multiple = multiple?.let { constant(it) })
    )
}

public fun submitAction(
    containerId: String,
    url: String,
    headers: List<DivActionSubmit.Request.Header>? = null,
    method: DivActionSubmit.Request.Method = DivActionSubmit.Request.Method.POST,
): DivActionTyped {
    return submitAction(
        containerId = constant(containerId),
        url = constant(url.toUri()),
        headers = headers,
        method = method,
    )
}

public fun submitAction(
    containerId: Expression<String>,
    url: Expression<Uri>,
    headers: List<DivActionSubmit.Request.Header>? = null,
    method: DivActionSubmit.Request.Method = DivActionSubmit.Request.Method.POST,
    onSuccessActions: List<DivAction>? = null,
    onFailActions: List<DivAction>? = null,
): DivActionTyped {
    return DivActionTyped.Submit(
        DivActionSubmit(
            containerId = containerId,
            request = DivActionSubmit.Request(
                headers = headers,
                method = constant(method),
                url = url,
            ),
            onSuccessActions = onSuccessActions,
            onFailActions = onFailActions,
        )
    )
}

public fun timerAction(id: String, action: DivActionTimer.Action): DivActionTyped {
    return DivActionTyped.Timer(
        DivActionTimer(
            id = constant(id),
            action = constant(action)
        )
    )
}

public fun updateStructureAction(
    name: String,
    path: String,
    value: DivTypedValue
): DivActionTyped {
    return DivActionTyped.UpdateStructure(
        DivActionUpdateStructure(
            path = constant(path),
            value = value,
            variableName = constant(name)
        )
    )
}

public fun menuItem(
    action: DivAction? = null,
    text: String
): DivAction.MenuItem {
    return DivAction.MenuItem(
        action = action,
        text = constant(text)
    )
}

public fun scrollToAction(
    id: String,
    destination: DivActionScrollDestination,
    animated: Boolean = true,
    duration: Expression<Long>? = null,
): DivActionTyped = DivActionTyped.ScrollTo(
    DivActionScrollTo(
        animated = constant(animated),
        duration = duration,
        destination = destination,
        id = constant(id),
    )
)

public fun scrollByAction(
    id: String,
    itemCount: Long = 0,
    offset: Long = 0,
    overflow: DivActionScrollBy.Overflow = DivActionScrollBy.Overflow.CLAMP,
    animated: Boolean = true,
    duration: Expression<Long>? = null,
): DivActionTyped = DivActionTyped.ScrollBy(
    DivActionScrollBy(
        animated = constant(animated),
        duration = duration,
        id = constant(id),
        itemCount = constant(itemCount),
        offset = constant(offset),
        overflow = constant(overflow),
    )
)
