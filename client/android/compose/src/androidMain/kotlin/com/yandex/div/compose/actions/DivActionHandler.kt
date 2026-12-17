package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.utils.toAndroidUri
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Url
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivActionExtensionAction
import com.yandex.div.model.DivActionTimer
import com.yandex.div.model.DivActionTyped
import com.yandex.div.model.DivDisappearAction
import com.yandex.div.model.DivDownloadCallbacks
import com.yandex.div.model.DivSightAction
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.action.DivScrollActionParser
import com.yandex.div.runtime.action.DivUntypedAction
import com.yandex.div.runtime.action.isDivAction
import com.yandex.div.runtime.expression.evaluate
import dev.zacsweers.metro.Inject

@DivViewScope
@Inject
internal class DivActionHandler(
    private val actionMenuHolder: ActionMenuHolder,
    private val animatorActionHandler: AnimatorActionHandler,
    private val externalActionHandler: DivExternalActionHandler,
    private val reporter: DivReporter,
    private val hapticActionHandler: HapticActionHandler,
    private val arrayActionsHandler: ArrayActionsHandler,
    private val clearFocusActionHandler: ClearFocusActionHandler,
    private val copyToClipboardActionHandler: CopyToClipboardActionHandler,
    private val dictSetValueActionHandler: DictSetValueActionHandler,
    private val downloadActionHandler: DownloadActionHandler,
    private val focusElementActionHandler: FocusElementActionHandler,
    private val scrollActionHandler: ScrollActionHandler,
    private val setCursorPositionActionHandler: SetCursorPositionActionHandler,
    private val setStateActionHandler: SetStateActionHandler,
    private val setStoredValueActionHandler: SetStoredValueActionHandler,
    private val setVariableActionHandler: SetVariableActionHandler,
    private val submitActionHandler: SubmitActionHandler,
    private val timerActionHandler: TimerActionHandler,
    private val tooltipActionHandler: TooltipActionHandler,
    private val updateStructureActionHandler: UpdateStructureActionHandler,
    private val videoActionHandler: VideoActionHandler
) {

    fun handle(
        context: DivActionHandlingContext,
        actions: List<DivAction>,
        source: DivActionSource,
    ) {
        actions.forEach {
            handle(context = context, action = it, source = source)
        }
    }

    fun handle(
        context: DivActionHandlingContext,
        action: DivAction,
        source: DivActionSource,
    ) {
        handle(
            context = context,
            action = DivActionBase(
                isEnabled = action.isEnabled,
                downloadCallbacks = action.downloadCallbacks,
                logId = action.logId,
                logUrl = action.logUrl,
                payload = action.payload,
                referer = action.referer,
                source = source,
                scopeId = action.scopeId,
                typed = action.typed,
                url = action.url
            ),
            menuAction = action,
        )
    }

    fun handle(context: DivActionHandlingContext, action: DivSightAction) {
        handle(
            context = context,
            action = DivActionBase(
                isEnabled = action.isEnabled,
                downloadCallbacks = action.downloadCallbacks,
                logId = action.logId,
                logUrl = null,
                payload = action.payload,
                referer = action.referer,
                source = if (action is DivDisappearAction) {
                    DivActionSource.DISAPPEAR
                } else {
                    DivActionSource.VISIBILITY
                },
                scopeId = action.scopeId,
                typed = action.typed,
                url = action.url
            )
        )
    }

    private fun handle(
        context: DivActionHandlingContext,
        action: DivActionBase,
        menuAction: DivAction? = null,
    ) {
        val expressionResolver = context.expressionResolver
        if (!action.isEnabled.evaluate(expressionResolver)) {
            return
        }
        val scopeId = action.scopeId?.evaluate(expressionResolver)

        val url = if (action.typed == null) action.url?.evaluate(expressionResolver) else null
        val actionData = DivActionData(
            id = action.logId?.evaluate(expressionResolver),
            payload = action.payload,
            source = action.source,
            url = url?.toAndroidUri(),
            logUrl = action.logUrl?.evaluate(expressionResolver)?.toAndroidUri(),
            referer = action.referer?.evaluate(expressionResolver)?.toAndroidUri(),
        )
        externalActionHandler.onActionTriggered(context, actionData)

        menuAction?.let { actionMenuHolder.showIfNeeded(it, expressionResolver) }

        val typedAction = action.typed ?: url?.let(::parseActionUrl)
        typedAction?.let {
            if (scopeId != null && !it.supportsScopeId) {
                reporter.reportError("div-action.scope_id not supported")
            }
            handle(
                context = context,
                action = it,
                actionData = actionData,
                scopeId = scopeId,
            )
            return
        }

        handleUrl(
            url = url,
            context = context,
            actionData = actionData,
            downloadCallbacks = action.downloadCallbacks,
            scopeId = scopeId,
        )
    }

    private fun handleUrl(
        url: Url?,
        context: DivActionHandlingContext,
        actionData: DivActionData,
        downloadCallbacks: DivDownloadCallbacks?,
        scopeId: String?,
    ) {
        val untypedAction = if (url?.isDivAction == true) {
            DivUntypedAction.parse(url)
        } else {
            null
        }
        if (scopeId != null && untypedAction?.supportsScopeId != true) {
            reporter.reportError("div-action.scope_id not supported")
        }
        if (url?.isDivAction == true) {
            untypedAction?.let {
                handle(
                    context = context,
                    action = it,
                    downloadCallbacks = downloadCallbacks,
                    scopeId = scopeId,
                )
            }
        } else {
            externalActionHandler.handle(
                context = context,
                action = actionData
            )
        }
    }

    private fun parseActionUrl(uri: Url): DivActionTyped? {
        if (!uri.isDivAction) return null
        return when {
            DivScrollActionParser.matchesScrollBy(uri.authority) ->
                DivScrollActionParser.parseScrollBy(uri, reporter::reportError)
                    ?.let { DivActionTyped.ScrollBy(it) }
            DivScrollActionParser.matches(uri.authority) ->
                DivScrollActionParser.parse(uri, reporter::reportError)
                    ?.let { DivActionTyped.ScrollTo(it) }
            else -> null
        }
    }

    private fun handle(
        context: DivActionHandlingContext,
        action: DivActionTyped,
        actionData: DivActionData,
        scopeId: String?,
    ) {
        when (action) {
            is DivActionTyped.AnimatorStart -> animatorActionHandler.handle(scopeId, action.value)
            is DivActionTyped.AnimatorStop -> animatorActionHandler.handle(scopeId, action.value)

            is DivActionTyped.ArrayInsertValue ->
                arrayActionsHandler.handle(context, action.value, scopeId)

            is DivActionTyped.ArrayRemoveValue ->
                arrayActionsHandler.handle(context, action.value, scopeId)

            is DivActionTyped.ArraySetValue ->
                arrayActionsHandler.handle(context, action.value, scopeId)

            is DivActionTyped.Haptic ->
                hapticActionHandler.handle(context, action.value)

            is DivActionTyped.ClearFocus -> clearFocusActionHandler.handle()

            is DivActionTyped.CopyToClipboard ->
                copyToClipboardActionHandler.handle(context, action.value)

            is DivActionTyped.Custom -> handleCustomAction(context, actionData, scopeId)

            is DivActionTyped.DictSetValue ->
                dictSetValueActionHandler.handle(context, action.value, scopeId)

            is DivActionTyped.Download ->
                downloadActionHandler.handle(context, action.value)

            is DivActionTyped.ExtensionAction -> notSupported(DivActionExtensionAction.TYPE)
            is DivActionTyped.FocusElement ->
                focusElementActionHandler.handle(context, action.value, scopeId)

            is DivActionTyped.HideTooltip ->
                tooltipActionHandler.handle(context, action.value)

            is DivActionTyped.ScrollBy -> scrollActionHandler.handle(context, action.value, scopeId)
            is DivActionTyped.ScrollTo -> scrollActionHandler.handle(context, action.value, scopeId)
            is DivActionTyped.SetCursorPosition ->
                setCursorPositionActionHandler.handle(context, action.value, scopeId)

            is DivActionTyped.SetState ->
                setStateActionHandler.handle(context, action.value)

            is DivActionTyped.SetStoredValue ->
                setStoredValueActionHandler.handle(context, action.value)

            is DivActionTyped.SetVariable ->
                setVariableActionHandler.handle(context, action.value, scopeId)

            is DivActionTyped.ShowTooltip ->
                tooltipActionHandler.handle(context, action.value)

            is DivActionTyped.Submit ->
                submitActionHandler.handle(context, action.value)

            is DivActionTyped.Timer -> {
                val resolver = context.expressionResolver
                val timer = action.value
                timerActionHandler.handle(
                    timer.id.evaluate(resolver),
                    DivActionTimer.Action.toString(timer.action.evaluate(resolver)),
                )
            }

            is DivActionTyped.UpdateStructure ->
                updateStructureActionHandler.handle(context, action.value, scopeId)

            is DivActionTyped.Video ->
                videoActionHandler.handle(context, action.value, scopeId)
        }
    }

    private fun handle(
        context: DivActionHandlingContext,
        action: DivUntypedAction,
        downloadCallbacks: DivDownloadCallbacks?,
        scopeId: String?,
    ) {
        when (action) {
            is DivUntypedAction.Download ->
                downloadActionHandler.handle(context, action, downloadCallbacks)

            is DivUntypedAction.HideTooltip ->
                tooltipActionHandler.handle(action)

            is DivUntypedAction.SetState ->
                setStateActionHandler.handle(action)

            is DivUntypedAction.SetStoredValue ->
                setStoredValueActionHandler.handle(action)

            is DivUntypedAction.SetVariable ->
                setVariableActionHandler.handle(context, action, scopeId)

            is DivUntypedAction.ShowTooltip ->
                tooltipActionHandler.handle(action)

            is DivUntypedAction.Timer ->
                timerActionHandler.handle(action.id, action.action)

            is DivUntypedAction.Video ->
                videoActionHandler.handle(context, action, scopeId)
        }
    }

    private fun handleCustomAction(
        context: DivActionHandlingContext,
        actionData: DivActionData,
        scopeId: String?,
    ) {
        val scope = scopeId?.let(context::findScope)
        externalActionHandler.handleCustomAction(
            context = context,
            action = DivCustomActionData(
                id = actionData.id,
                payload = actionData.payload,
                source = actionData.source,
                scopeId = scopeId,
                scopeExpressionResolver = scope?.expressionResolver,
                scopeVariableSource = scope?.variableSource,
            )
        )
    }

    private fun notSupported(name: String) {
        reporter.reportError("Action not supported: $name")
    }
}

private class DivActionBase(
    val isEnabled: Expression<Boolean>,
    val downloadCallbacks: DivDownloadCallbacks?,
    val logId: Expression<String>?,
    val logUrl: Expression<Url>?,
    val payload: JsonObject?,
    val referer: Expression<Url>?,
    val source: DivActionSource,
    val scopeId: Expression<String>?,
    val typed: DivActionTyped?,
    val url: Expression<Url>?,
)

private val DivActionTyped.supportsScopeId: Boolean
    get() = when (this) {
        is DivActionTyped.AnimatorStart,
        is DivActionTyped.AnimatorStop,
        is DivActionTyped.Custom,
        is DivActionTyped.FocusElement,
        is DivActionTyped.SetCursorPosition,
        is DivActionTyped.SetVariable,
        is DivActionTyped.DictSetValue,
        is DivActionTyped.ArrayInsertValue,
        is DivActionTyped.ArrayRemoveValue,
        is DivActionTyped.ArraySetValue,
        is DivActionTyped.UpdateStructure,
        is DivActionTyped.ScrollBy,
        is DivActionTyped.ScrollTo,
        is DivActionTyped.Video -> true
        else -> false
    }

private val DivUntypedAction.supportsScopeId: Boolean
    get() = when (this) {
        is DivUntypedAction.SetVariable,
        is DivUntypedAction.Video -> true

        is DivUntypedAction.Download,
        is DivUntypedAction.HideTooltip,
        is DivUntypedAction.SetState,
        is DivUntypedAction.SetStoredValue,
        is DivUntypedAction.ShowTooltip,
        is DivUntypedAction.Timer -> false
    }
