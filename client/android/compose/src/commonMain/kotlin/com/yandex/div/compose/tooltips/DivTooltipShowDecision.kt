package com.yandex.div.compose.tooltips

/**
 * The host's decision on a tooltip show request.
 *
 * @property allowsShow whether the tooltip may be shown.
 */
public data class DivTooltipShowDecision(
    val allowsShow: Boolean,
)
