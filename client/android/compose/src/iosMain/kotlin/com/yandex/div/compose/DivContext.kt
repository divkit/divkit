package com.yandex.div.compose

import androidx.annotation.VisibleForTesting
import coil3.PlatformContext
import com.yandex.div.compose.di.DivConfigurationModule
import com.yandex.div.compose.di.DivContextComponent
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.compose.internal.DivDebugFeatures
import com.yandex.div.compose.patch.DivPatcher
import com.yandex.div.compose.tooltips.DivTooltipController
import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.DivData
import dev.zacsweers.metro.createGraphFactory

public actual class DivContext private actual constructor(
    internal actual val component: DivContextComponent
) {

    /**
     * Creates a [DivContext] with provided [DivConfiguration].
     */
    public constructor(
        configuration: DivConfiguration
    ) : this(createComponent(configuration, DivDebugConfiguration.Default))

    /**
     * Creates a [DivContext] with provided [DivConfiguration] and [DivDebugConfiguration].
     *
     * Do not use this constructor in production environment.
     */
    @InternalApi
    public constructor(
        configuration: DivConfiguration,
        debugConfiguration: DivDebugConfiguration
    ) : this(createComponent(configuration, debugConfiguration))

    @InternalApi
    @VisibleForTesting
    public actual val debugFeatures: DivDebugFeatures
        get() = component.debugFeatures

    @ExperimentalApi
    public actual val patcher: DivPatcher
        get() = component.patcher

    public actual val tooltipController: DivTooltipController
        get() = component.tooltipController

    public actual fun clearViewContext(data: DivData) {
        component.viewContextStorage.remove(data)
    }
}

private fun createComponent(
    configuration: DivConfiguration,
    debugConfiguration: DivDebugConfiguration
): DivContextComponent {
    return createGraphFactory<DivContextComponent.Builder>().build(
        platformContext = PlatformContext.INSTANCE,
        configuration = DivConfigurationModule(configuration, debugConfiguration),
    )
}
