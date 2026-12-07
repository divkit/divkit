package com.yandex.div.compose.tooltips

import androidx.compose.runtime.snapshotFlow
import com.yandex.div.compose.DivView
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.di.Names
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Controls tooltips rendered by a single [DivView].
 *
 * Showing a tooltip requires its anchor to be currently composed and laid out. Android View
 * attachment is not tracked separately.
 */
@DivViewScope
@Inject
public class DivTooltipController internal constructor(
    @param:Named(Names.CARD_ID)
    private val cardId: String,
    @param:Named(Names.MAIN_COROUTINE_SCOPE)
    private val coroutineScope: CoroutineScope,
    private val tooltipStateStorage: TooltipStateStorage,
) {
    private val mutableEvents = MutableSharedFlow<DivTooltipEvent>()
    private val mutableAvailableTooltips = MutableStateFlow<Set<String>>(emptySet())
    private val availabilityCollectionJob: Job = coroutineScope.launch {
        snapshotFlow { tooltipStateStorage.availableTooltipIds() }.collect {
            mutableAvailableTooltips.value = it
        }
    }

    /** Popup content composition lifecycle events from both Div actions and controller commands. */
    public val events: SharedFlow<DivTooltipEvent> = mutableEvents.asSharedFlow()

    /** Tooltips whose anchors are currently composed and laid out in this card. */
    public val availableTooltips: StateFlow<Set<String>> = mutableAvailableTooltips.asStateFlow()

    /**
     * Shows a tooltip if its anchor is currently composed and laid out. Android View attachment is
     * not tracked separately.
     *
     * [multiple] allows a tooltip to be shown again after its content has left composition.
     * Otherwise each tooltip can be shown once for this card's view context. Already requested
     * tooltips are not duplicated, and different tooltips are independent.
     *
     * @return `true` when the request is accepted, including when the tooltip is already requested;
     * `false` when the card's [DivView] is not currently composed, or the tooltip anchor is not
     * currently composed or not laid out, or the tooltip was already shown and [multiple] is false,
     * or the configured [DivTooltipRestrictor] vetoes the show.
     * Popup content composition lifecycle is reported separately through [events].
     */
    public fun showTooltip(
        tooltipId: String,
        multiple: Boolean,
    ): Boolean {
        if (!tooltipStateStorage.isAvailable(tooltipId)) return false

        return tooltipStateStorage.show(tooltipId, multiple = multiple)
    }

    /**
     * Hides a requested tooltip.
     *
     * @return `true` when a request was removed; `false` when the tooltip was not requested. Popup
     * content leaving composition is reported separately through [events].
     */
    public fun hideTooltip(tooltipId: String): Boolean {
        return tooltipStateStorage.hide(tooltipId)
    }

    /**
     * Cancels all requested tooltips for this card.
     *
     * @return `true` when the command was accepted, including when the card had no requested
     * tooltips. Popup content leaving composition is reported separately through [events].
     */
    public fun cancelTooltips(): Boolean {
        tooltipStateStorage.cancelAll()
        return true
    }

    internal fun onShown(tooltipId: String) {
        tooltipStateStorage.onShown(tooltipId)
        publish(DivTooltipEvent.Shown(cardId, tooltipId))
    }

    internal fun onDismissed(tooltipId: String) {
        publish(DivTooltipEvent.Dismissed(cardId, tooltipId))
    }

    internal fun dispose() {
        availabilityCollectionJob.cancel()
        mutableAvailableTooltips.value = emptySet()
    }

    private fun publish(event: DivTooltipEvent) {
        coroutineScope.launch {
            mutableEvents.emit(event)
        }
    }
}
