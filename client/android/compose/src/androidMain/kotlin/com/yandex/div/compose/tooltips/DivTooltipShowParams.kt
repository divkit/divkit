package com.yandex.div.compose.tooltips

/**
 * The card and tooltip IDs and the repeat flag from a tooltip show request.
 *
 * [cardId] is the card's `log_id`. [multiple] allows a repeat show after dismissal.
 */
public class DivTooltipShowParams internal constructor(
    public val cardId: String,
    public val tooltipId: String,
    public val multiple: Boolean,
)
