// Copyright 2026 Yandex LLC. All rights reserved.

package com.yandex.div.compose.tooltips

import com.yandex.div.compose.DivContext
import com.yandex.div.compose.context.DivViewContextStorage
import com.yandex.div.compose.di.DivContextScope
import com.yandex.div.compose.di.Names
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/**
 * Controls tooltips in the cards composed in a [DivContext].
 */
@DivContextScope
@Inject
public class DivTooltipController internal constructor(
    private val cards: DivViewContextStorage,
    @param:Named(Names.MAIN_COROUTINE_SCOPE)
    private val coroutineScope: CoroutineScope,
) {
    private val mutableEvents = MutableSharedFlow<DivTooltipEvent>()

    /**
     * Popup lifecycle events from Div actions and commands. Collect before composing the cards.
     */
    public val events: SharedFlow<DivTooltipEvent> = mutableEvents.asSharedFlow()

    /**
     * Returns whether the tooltip's anchor is composed, including while it waits for layout.
     */
    public fun hasTooltip(cardId: String, tooltipId: String): Boolean =
        cards.get(cardId)?.component?.tooltipStateStorage?.getAnchor(tooltipId) != null

    /**
     * Returns whether a tooltip of the card is on screen: from [DivTooltipEvent.Shown] to
     * [DivTooltipEvent.Dismissed], including the exit animation.
     */
    public fun hasDisplayedTooltips(cardId: String): Boolean =
        cards.get(cardId)?.component?.tooltipStateStorage?.hasDisplayedTooltips() ?: false

    /**
     * Shows a tooltip once its composed anchor has been laid out.
     *
     * [multiple] allows the tooltip to be shown again after dismissal.
     *
     * @return `true` when the request is accepted, including when it is already requested.
     * Returns `false` if the anchor is missing, the request is cancelled while waiting for layout,
     * the tooltip has already been shown and [multiple] is false, or the configured
     * [DivTooltipRestrictor] vetoes the show. Observe [events] for actual shows and dismissals.
     */
    public suspend fun showTooltip(cardId: String, tooltipId: String, multiple: Boolean): Boolean =
        cards.get(cardId)?.component?.tooltipStateStorage?.showWhenLaidOut(tooltipId, multiple)
            ?: false

    /**
     * @return `true` if a tooltip request was removed, including one waiting for layout.
     */
    public fun hideTooltip(cardId: String, tooltipId: String): Boolean =
        cards.get(cardId)?.component?.tooltipStateStorage?.hide(tooltipId) ?: false

    /**
     * Cancels requested tooltips for the card, including shows waiting for layout.
     *
     * @return `true` when a context is bound to [cardId], including after its view leaves
     * composition and until the host clears the card's view context.
     */
    public fun cancelTooltips(cardId: String): Boolean {
        val storage = cards.get(cardId)?.component?.tooltipStateStorage ?: return false
        storage.cancelAll()
        return true
    }

    internal fun onShown(cardId: String, tooltipId: String) {
        publish(DivTooltipEvent.Shown(cardId, tooltipId))
    }

    internal fun onDismissed(cardId: String, tooltipId: String) {
        publish(DivTooltipEvent.Dismissed(cardId, tooltipId))
    }

    private fun publish(event: DivTooltipEvent) {
        coroutineScope.launch {
            mutableEvents.emit(event)
        }
    }
}
