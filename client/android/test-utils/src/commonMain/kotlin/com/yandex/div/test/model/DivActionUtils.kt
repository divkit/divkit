package com.yandex.div.test.model

import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Url
import com.yandex.div.model.ContentText
import com.yandex.div.model.ContentUrl
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivActionAnimatorStart
import com.yandex.div.model.DivActionAnimatorStop
import com.yandex.div.model.DivActionArrayInsertValue
import com.yandex.div.model.DivActionArrayRemoveValue
import com.yandex.div.model.DivActionArraySetValue
import com.yandex.div.model.DivActionClearFocus
import com.yandex.div.model.DivActionCopyToClipboard
import com.yandex.div.model.DivActionCopyToClipboardContent
import com.yandex.div.model.DivActionCustom
import com.yandex.div.model.DivActionDictSetValue
import com.yandex.div.model.DivActionDownload
import com.yandex.div.model.DivActionFocusElement
import com.yandex.div.model.DivActionHaptic
import com.yandex.div.model.DivActionHideTooltip
import com.yandex.div.model.DivActionScrollBy
import com.yandex.div.model.DivActionScrollDestination
import com.yandex.div.model.DivActionScrollTo
import com.yandex.div.model.DivActionSetCursorPosition
import com.yandex.div.model.DivActionSetState
import com.yandex.div.model.DivActionSetStoredValue
import com.yandex.div.model.DivActionSetVariable
import com.yandex.div.model.DivActionShowTooltip
import com.yandex.div.model.DivActionSubmit
import com.yandex.div.model.DivActionTimer
import com.yandex.div.model.DivActionTyped
import com.yandex.div.model.DivActionUpdateStructure
import com.yandex.div.model.DivAnimationDirection
import com.yandex.div.model.DivAnimationInterpolator
import com.yandex.div.model.DivCount
import com.yandex.div.model.DivDownloadCallbacks
import com.yandex.div.model.DivTypedValue
import com.yandex.div.model.expression.Expression

public fun action(
    id: String? = null,
    isEnabled: Boolean = true,
    menuItems: List<DivAction.MenuItem>? = null,
    payload: JsonObject? = null,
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
        logUrl = logUrl?.let { constant(Url.createUnchecked(it)) },
        menuItems = menuItems,
        payload = payload,
        referer = referer?.let { constant(Url.createUnchecked(it)) },
        scopeId = scopeId?.let { constant(it) },
        typed = typed,
        url = url?.let { constant(Url.createUnchecked(it)) }
    )
}

public fun action(
    id: String? = null,
    isEnabled: Boolean = true,
    menuItems: List<DivAction.MenuItem>? = null,
    payload: JsonObject? = null,
    typed: DivActionTyped? = null,
    url: Expression<Url>,
    logUrl: String? = null,
    referer: String? = null,
    scopeId: String? = null,
    downloadCallbacks: DivDownloadCallbacks? = null,
): DivAction {
    return DivAction(
        isEnabled = constant(isEnabled),
        downloadCallbacks = downloadCallbacks,
        logId = id?.let { constant(it) },
        logUrl = logUrl?.let { constant(Url.createUnchecked(it)) },
        menuItems = menuItems,
        payload = payload,
        referer = referer?.let { constant(Url.createUnchecked(it)) },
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

public fun copyUrlToClipboardAction(value: Expression<Url>): DivActionTyped =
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
        url = constant(Url.createUnchecked(url)),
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
        url = constant(Url.createUnchecked(url)),
        headers = headers,
        method = method,
    )
}

public fun submitAction(
    containerId: Expression<String>,
    url: Expression<Url>,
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
