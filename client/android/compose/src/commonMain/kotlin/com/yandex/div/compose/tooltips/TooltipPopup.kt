package com.yandex.div.compose.tooltips

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.PopupProperties
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.di.WithLocalComponent
import com.yandex.div.compose.di.handleActions
import com.yandex.div.compose.expressions.observedIntValue
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.state.LocalDivStatePath
import com.yandex.div.compose.utils.PlatformPopup
import com.yandex.div.compose.utils.observedPxValue
import com.yandex.div.compose.views.DivBlockLayoutParams
import com.yandex.div.compose.views.DivBlockView
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivTooltip
import com.yandex.div.model.DivTooltipMode
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * Renders a single tooltip as a popup positioned relative to its registered anchor.
 *
 * The popup observes anchor bounds via [TooltipAnchorEntry.bounds] and is dismissed:
 * - automatically after [DivTooltip.duration] (unless `duration == 0`),
 * - on back press or outside tap in modal mode,
 * - on outside tap when `close_by_tap_outside == true`,
 * - or explicitly via [TooltipStateStorage.hide].
 *
 * Caller owns the rendered/exiting lifecycle: when [isVisible] flips to `false`,
 * the popup plays its exit transition; once it completes [onHidden] is
 * invoked so the caller can dispose this composable.
 */
@Composable
internal fun TooltipPopup(
    anchorEntry: TooltipAnchorEntry,
    isVisible: Boolean,
    onShown: () -> Unit,
    onDismissRequested: () -> Unit,
    onHidden: () -> Unit,
    onDismissed: () -> Unit,
) {
    val tooltip = anchorEntry.tooltip
    TooltipDurationEffect(tooltip, isVisible, onDismissRequested)

    val animationsEnabled = LocalComponent.current.animationConfiguration.isEnabled
    val enterTransition = if (animationsEnabled) {
        tooltip.observedEnterTransition()
    } else {
        EnterTransition.None
    }
    val exitTransition = if (animationsEnabled) {
        tooltip.observedExitTransition()
    } else {
        ExitTransition.None
    }
    TooltipExitEffect(tooltip, isVisible, exitTransition, onHidden)

    val isModal = tooltip.mode is DivTooltipMode.Modal
    val closeByTapOutside = tooltip.closeByTapOutside.observedValue()
    val positionProvider = anchorEntry.observedPositionProvider(
        fullScreen = tooltip.substrateDiv != null
    )
    val onTapOutside = rememberTapOutsideHandler(
        actions = tooltip.tapOutsideActions,
        closeByTapOutside = closeByTapOutside,
        onDismiss = onDismissRequested
    )
    val touchInput = rememberTooltipInput(isModal)
    PlatformPopup(
        positionProvider = positionProvider,
        onDismissRequest = onTapOutside,
        properties = PopupProperties(
            focusable = isModal,
            dismissOnBackPress = true,
            dismissOnClickOutside = closeByTapOutside || isModal,
            clippingEnabled = false,
        ),
    ) {
        CompositionLocalProvider(
            LocalTooltipContent provides true,
            LocalTooltipInput provides touchInput,
        ) {
            TooltipPopupContent(
                anchorEntry = anchorEntry,
                positionProvider = positionProvider,
                isVisible = isVisible,
                enterTransition = enterTransition,
                exitTransition = exitTransition,
                onTapOutside = onTapOutside,
                onShown = onShown,
                onDismissed = onDismissed,
            )
        }
    }
}

@Composable
private fun TooltipLifecycleEffect(
    tooltipId: String,
    onShown: () -> Unit,
    onDismissed: () -> Unit,
) {
    DisposableEffect(tooltipId) {
        onShown()
        onDispose(onDismissed)
    }
}

@Composable
private fun TooltipDurationEffect(
    tooltip: DivTooltip,
    isVisible: Boolean,
    onDismissRequested: () -> Unit,
) {
    val duration = tooltip.duration.observedValue()
    LaunchedEffect(tooltip.id, isVisible, duration) {
        if (isVisible && duration > 0L) {
            delay(duration.milliseconds)
            onDismissRequested()
        }
    }
}

@Composable
private fun TooltipExitEffect(
    tooltip: DivTooltip,
    isVisible: Boolean,
    exitTransition: ExitTransition,
    onHidden: () -> Unit,
) {
    val duration = if (exitTransition == ExitTransition.None) {
        0
    } else {
        tooltip.animationOut?.duration?.observedIntValue() ?: DEFAULT_TOOLTIP_TRANSITION_DURATION_MS
    }
    LaunchedEffect(tooltip.id, isVisible, duration) {
        if (!isVisible) {
            delay(duration.milliseconds)
            onHidden()
        }
    }
}

@Composable
private fun TooltipAnchorEntry.observedPositionProvider(
    fullScreen: Boolean
): TooltipPositionProvider {
    return TooltipPositionProvider(
        position = tooltip.position.observedValue(),
        anchorBounds = bounds.value,
        offset = IntOffset(
            x = tooltip.offset?.x?.observedPxValue()?.toInt() ?: 0,
            y = tooltip.offset?.y?.observedPxValue()?.toInt() ?: 0,
        ),
        fullScreen = fullScreen,
    )
}

@Composable
private fun TooltipPopupContent(
    anchorEntry: TooltipAnchorEntry,
    positionProvider: TooltipPositionProvider,
    isVisible: Boolean,
    enterTransition: EnterTransition,
    exitTransition: ExitTransition,
    onTapOutside: () -> Unit,
    onShown: () -> Unit,
    onDismissed: () -> Unit,
) {
    val tooltip = anchorEntry.tooltip
    val substrate = tooltip.substrateDiv
    if (substrate == null) {
        AnimatedVisibility(
            visible = isVisible,
            enter = enterTransition,
            exit = exitTransition,
        ) {
            TooltipLifecycleEffect(tooltip.id, onShown, onDismissed)
            anchorEntry.TooltipDiv(tooltip.div, tooltipStateNamespace(tooltip.id))
        }
        return
    }

    val visibilityState = remember { MutableTransitionState(false) }
    visibilityState.targetState = isVisible
    val transition = rememberTransition(visibilityState, label = "Tooltip with substrate")
    val handlesSubstrateTaps = remember(substrate) { substrate.hasTooltipActions() }
    Box(Modifier.fillMaxSize().tooltipInput(onTapOutside)) {
        transition.AnimatedVisibility(
            visible = { it },
            enter = if (enterTransition == EnterTransition.None) {
                EnterTransition.None
            } else {
                tooltip.observedSubstrateEnterTransition()
            },
            exit = if (exitTransition == ExitTransition.None) {
                ExitTransition.None
            } else {
                tooltip.observedSubstrateExitTransition()
            },
        ) {
            anchorEntry.TooltipDiv(
                data = substrate,
                stateNamespace = tooltipSubstrateStateNamespace(tooltip.id),
                layoutParams = DivBlockLayoutParams(blockTapPropagation = handlesSubstrateTaps),
            )
        }
        BringToTop(tooltip.bringToTopId, Modifier.matchParentSize())
        transition.AnimatedVisibility(
            modifier = Modifier.tooltipPosition(positionProvider),
            visible = { it },
            enter = enterTransition,
            exit = exitTransition,
        ) {
            TooltipLifecycleEffect(tooltip.id, onShown, onDismissed)
            anchorEntry.TooltipDiv(
                data = tooltip.div,
                stateNamespace = tooltipStateNamespace(tooltip.id),
                layoutParams = DivBlockLayoutParams(blockTapPropagation = true),
            )
        }
    }
}

@Composable
private fun TooltipAnchorEntry.TooltipDiv(
    data: Div,
    stateNamespace: String,
    layoutParams: DivBlockLayoutParams = DivBlockLayoutParams.Default,
) {
    val statePath = LocalDivStatePath.current.withNamespace(stateNamespace)
    WithLocalComponent(localComponent) {
        CompositionLocalProvider(LocalDivStatePath provides statePath) {
            DivBlockView(data = data, layoutParams = layoutParams)
        }
    }
}

private fun Modifier.tooltipPosition(provider: TooltipPositionProvider): Modifier = layout {
    measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val windowSize = IntSize(constraints.maxWidth, constraints.maxHeight)
    layout(windowSize.width, windowSize.height) {
        val position = provider.calculateTooltipPosition(
            windowSize = windowSize,
            popupContentSize = IntSize(placeable.width, placeable.height),
        )
        placeable.place(position.x, position.y)
    }
}

@Composable
private fun rememberTapOutsideHandler(
    actions: List<DivAction>?,
    closeByTapOutside: Boolean,
    onDismiss: () -> Unit
): () -> Unit {
    val localComponent = LocalComponent.current
    return remember(actions, closeByTapOutside, onDismiss, localComponent) {
        {
            if (!actions.isNullOrEmpty()) {
                localComponent.handleActions(actions = actions, source = DivActionSource.TAP)
            }
            if (closeByTapOutside) {
                onDismiss()
            }
        }
    }
}

private fun Div.hasTooltipActions(): Boolean {
    val divBase = value()
    if (!divBase.selectedActions.isNullOrEmpty()) {
        return true
    }

    return when (this) {
        is Div.Container -> value.run { hasActions(action, actions, doubletapActions, longtapActions) } ||
            value.items?.any { it.hasTooltipActions() } == true

        is Div.Custom -> value.items?.any { it.hasTooltipActions() } == true
        is Div.Gallery -> true
        is Div.GifImage -> value.run { hasActions(action, actions, doubletapActions, longtapActions) }
        is Div.Grid -> value.run { hasActions(action, actions, doubletapActions, longtapActions) } ||
            value.items?.any { it.hasTooltipActions() } == true

        is Div.Image -> value.run { hasActions(action, actions, doubletapActions, longtapActions) }
        is Div.Indicator -> false
        is Div.Input -> true
        is Div.Pager -> true
        is Div.Select -> true
        is Div.Separator -> value.run { hasActions(action, actions, doubletapActions, longtapActions) }
        is Div.Slider -> true
        is Div.State -> value.run { hasActions(action, actions, doubletapActions, longtapActions) } ||
            value.states.any { state -> state.div?.hasTooltipActions() == true }

        is Div.Switch -> true
        is Div.Tabs -> true
        is Div.Text -> value.run { hasActions(action, actions, doubletapActions, longtapActions) }
        is Div.Video -> false
    }
}

private fun hasActions(
    action: DivAction?,
    actions: List<DivAction>?,
    doubletapActions: List<DivAction>?,
    longtapActions: List<DivAction>?,
): Boolean {
    return action != null ||
        !actions.isNullOrEmpty() ||
        !doubletapActions.isNullOrEmpty() ||
        !longtapActions.isNullOrEmpty()
}
