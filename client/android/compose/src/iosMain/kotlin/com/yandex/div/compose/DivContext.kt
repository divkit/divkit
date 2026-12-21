package com.yandex.div.compose

import coil3.PlatformContext
import com.yandex.div.compose.di.DivConfigurationModule
import com.yandex.div.compose.di.DivContextComponent
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.core.annotations.InternalApi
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
