package com.yandex.div.compose

import androidx.annotation.VisibleForTesting
import com.yandex.div.compose.di.DivContextComponent
import com.yandex.div.compose.internal.DivDebugFeatures
import com.yandex.div.compose.patch.DivPatcher
import com.yandex.div.compose.tooltips.DivTooltipController
import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.DivData

/**
 * Dependencies and shared state for rendering DivKit cards.
 */
public expect class DivContext private constructor(
    component: DivContextComponent,
) {
    internal val component: DivContextComponent

    @InternalApi
    @VisibleForTesting
    public val debugFeatures: DivDebugFeatures

    /**
     * Applies patches to this context's cards.
     */
    @ExperimentalApi
    public val patcher: DivPatcher

    /**
     * Exposes tooltip controls and lifecycle events for all cards composed in this [DivContext].
     */
    public val tooltipController: DivTooltipController

    /**
     * Releases the card context associated with [data], including any patches applied to it.
     * Call only when no active view in this [DivContext] uses [data].
     */
    public fun clearViewContext(data: DivData)
}
