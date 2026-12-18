package com.yandex.div.core.view2.animations

import android.content.Context
import androidx.lifecycle.lifecycleScope
import com.yandex.div.core.Disposable
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.dagger.DivScope
import com.yandex.div.core.dagger.Names
import com.yandex.div.core.view2.Div2View
import com.yandex.div.render.common.animation.DivAnimationsEnabledProvider
import com.yandex.div.render.common.animation.SystemAnimationConfiguration
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Named

@DivScope
@InternalApi
class DivAnimationsEnabledController @Inject constructor(
    @Named(Names.THEMED_CONTEXT) context: Context,
    private val provider: DivAnimationsEnabledProvider,
) {
    private val systemConfiguration = SystemAnimationConfiguration(context)

    fun isEnabled(): Boolean =
        systemConfiguration.isEnabled && provider.isAnimationsEnabled()

    fun observe(divView: Div2View, observer: () -> Unit): Disposable {
        val scope = divView.context.lifecycleOwner?.lifecycleScope ?: MainScope()
        val job = scope.launch {
            provider.animationsEnabled.drop(1).collect { observer() }
        }
        return Disposable { job.cancel() }
    }
}
