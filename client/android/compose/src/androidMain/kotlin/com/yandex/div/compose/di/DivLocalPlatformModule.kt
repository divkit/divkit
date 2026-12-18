package com.yandex.div.compose.di

import com.yandex.div.compose.variables.DivPropertyVariableExecutor
import com.yandex.div.runtime.variable.PropertyVariableExecutor
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

/**
 * Temporary module while [DivPropertyVariableExecutor] depends on action handling in `androidMain`.
 * Once the executor moves to `commonMain`, move its binding to [DivLocalModule] and remove this module.
 */
@BindingContainer
internal interface DivLocalPlatformModule {

    @Binds
    fun bindPropertyVariableExecutor(impl: DivPropertyVariableExecutor): PropertyVariableExecutor
}
