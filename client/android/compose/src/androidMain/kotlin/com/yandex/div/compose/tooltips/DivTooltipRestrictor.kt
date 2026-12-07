package com.yandex.div.compose.tooltips

/**
 * Lets the host veto a tooltip show requested by Div markup or [DivTooltipController].
 */
public fun interface DivTooltipRestrictor {
    /**
     * Returns the host's decision while DivKit handles the show request.
     *
     * Observe [DivTooltipController.events] to record when the tooltip content enters composition.
     */
    public fun decideShow(params: DivTooltipShowParams): DivTooltipShowDecision
}
