package com.yandex.div.compose.di

import android.view.View
import com.yandex.div.compose.patch.AndroidPatchLayoutObserver
import com.yandex.div.compose.patch.PatchLayoutObserver
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides

@BindingContainer
internal actual interface DivViewPlatformModule {

    companion object {
        @Provides
        fun providePatchLayoutObserver(): PatchLayoutObserver<View> = AndroidPatchLayoutObserver
    }
}
