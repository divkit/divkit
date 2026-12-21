package com.yandex.div.compose.di

import android.view.View
import com.yandex.div.compose.actions.ActionBlockLocatorFactory
import com.yandex.div.compose.actions.AndroidActionBlockLocatorFactory
import com.yandex.div.compose.patch.AndroidPatchLayoutObserver
import com.yandex.div.compose.patch.PatchLayoutObserver
import com.yandex.div.compose.state.DivStateStorage
import com.yandex.div.compose.state.RootStateProvider
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Provides

@BindingContainer
internal actual interface DivViewPlatformModule {

    @Binds
    fun bindActionBlockLocatorFactory(
        impl: AndroidActionBlockLocatorFactory
    ): ActionBlockLocatorFactory

    @Binds
    fun bindRootStateProvider(impl: DivStateStorage): RootStateProvider

    companion object {
        @Provides
        fun providePatchLayoutObserver(): PatchLayoutObserver<View> = AndroidPatchLayoutObserver
    }
}
