package com.yandex.div.compose.di

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.triggers.onComposition
import com.yandex.div.compose.variables.VariableAndConstantProvider
import com.yandex.div.model.DivBase
import com.yandex.div.runtime.function.FunctionProviderDecorator
import dev.zacsweers.metro.GraphExtension
import dev.zacsweers.metro.Provides

@DivLocalScope
@GraphExtension(
    bindingContainers = [DivLocalModule::class]
)
internal actual interface DivLocalComponent :
    DivLocalDependencies,
    DivViewPlatformDependencies {

    @GraphExtension.Factory
    interface Builder {
        fun build(
            @Provides functionProvider: FunctionProviderDecorator,
            @Provides variableProvider: VariableAndConstantProvider
        ): DivLocalComponent
    }
}

@Composable
internal inline fun WithLocalComponent(
    data: DivBase,
    crossinline content: @Composable () -> Unit
) {
    if (!data.declaresLocalScope) {
        return content()
    }

    val parentComponent = LocalComponent.current
    val component = LocalDivViewContext.current.getLocalComponent(
        data = data,
        parentComponent = parentComponent
    )
    if (component === parentComponent) {
        return content()
    }
    component.triggerStorage.onComposition()
    CompositionLocalProvider(LocalComponent provides component) {
        content()
    }
}
