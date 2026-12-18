package com.yandex.div.compose.animation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.yandex.div.render.common.animation.DivAnimationsEnabledProvider

internal class AnimationConfiguration(
    private val systemAnimationsEnabled: () -> Boolean,
    private val provider: DivAnimationsEnabledProvider,
) {
    val isEnabled: Boolean
        get() = systemAnimationsEnabled() && provider.isAnimationsEnabled()

    @Composable
    fun isEnabledAsState(): Boolean {
        val enabled by provider.animationsEnabled.collectAsState()
        return systemAnimationsEnabled() && enabled
    }
}
