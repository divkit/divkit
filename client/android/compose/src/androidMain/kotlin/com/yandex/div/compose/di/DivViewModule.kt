package com.yandex.div.compose.di

import android.view.View
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import com.yandex.div.compose.actions.TimerCommandExecutor
import com.yandex.div.compose.context.RootFunctions
import com.yandex.div.compose.patch.AndroidPatchLayoutObserver
import com.yandex.div.compose.patch.PatchLayoutObserver
import com.yandex.div.compose.storedvalues.DivStoredValuesStorage
import com.yandex.div.compose.storedvalues.LazyStoredValuesStorage
import com.yandex.div.compose.timers.TimerStorage
import com.yandex.div.compose.variables.ScopedVariableProvider
import com.yandex.div.core.expression.variables.DivVariableController
import com.yandex.div.evaluable.ScopedStoredValueProvider
import com.yandex.div.evaluable.function.GeneratedBuiltinFunctionProvider
import com.yandex.div.internal.expressions.FunctionProviderDecorator
import com.yandex.div2.DivData
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides

@BindingContainer
internal interface DivViewModule {

    @Binds
    fun bindStoredValuesStorage(impl: LazyStoredValuesStorage): DivStoredValuesStorage

    @Binds
    fun bindStoredValueProvider(impl: LazyStoredValuesStorage): ScopedStoredValueProvider

    @Binds
    fun bindTimerCommandExecutor(impl: TimerStorage): TimerCommandExecutor

    companion object {

        @Provides
        fun providePatchLayoutObserver(): PatchLayoutObserver<View> = AndroidPatchLayoutObserver

        @Provides
        @Named(Names.CARD_ID)
        fun provideCardId(data: DivData): String = data.logId

        @Provides
        @DivViewScope
        @Named(Names.ROOT_LOCAL_COMPONENT)
        fun provideRootLocalComponent(
            data: DivData,
            rootFunctions: RootFunctions,
            componentBuilder: DivLocalComponent.Builder,
            @Named(Names.HOST_VARIABLES)
            hostVariableController: DivVariableController,
        ): DivLocalComponent {
            val variableProvider = ScopedVariableProvider(
                controller = DivVariableController(hostVariableController),
                parent = null,
            )
            val baseFunctionProvider = FunctionProviderDecorator(GeneratedBuiltinFunctionProvider)
            val component = componentBuilder.build(
                functionProvider = baseFunctionProvider + rootFunctions.get(data),
                variableProvider = variableProvider,
            )

            data.variables.orEmpty().forEach { variableData ->
                component.variableAdapter.convert(variableData)?.let(variableProvider::declare)
            }

            return component
        }

        @Provides
        @DivViewScope
        fun provideStates(data: DivData): MutableState<List<DivData.State>> {
            return mutableStateOf(data.states)
        }
    }
}
