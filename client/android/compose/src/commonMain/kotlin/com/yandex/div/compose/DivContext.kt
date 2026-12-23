package com.yandex.div.compose

import androidx.annotation.VisibleForTesting
import com.yandex.div.compose.di.DivContextComponent
import com.yandex.div.compose.internal.DivDebugFeatures
import com.yandex.div.compose.tooltips.DivTooltipController
import com.yandex.div.core.annotations.InternalApi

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
     * Exposes tooltip controls and lifecycle events for all cards composed in this [DivContext].
     */
    public val tooltipController: DivTooltipController
}
