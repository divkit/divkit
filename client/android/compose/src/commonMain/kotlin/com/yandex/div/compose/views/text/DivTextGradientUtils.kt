package com.yandex.div.compose.views.text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.graphics.Brush
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.utils.gradient.observeLinearGradient
import com.yandex.div.compose.utils.gradient.observeRadialGradient
import com.yandex.div.model.DivAnimatedTextGradient
import com.yandex.div.model.DivStaticTextGradient
import com.yandex.div.model.DivTextGradient
import com.yandex.div.render.common.gradient.AnimatedGradientMath

@Composable
internal fun DivTextGradient.observedValue(): Brush? {
    return when (this) {
        is DivTextGradient.Linear -> value.observeLinearGradient()
        is DivTextGradient.Radial -> value.observeRadialGradient()
        is DivTextGradient.Animated -> value.observedValue()
    }
}

@Composable
private fun DivAnimatedTextGradient.observedValue(): Brush? {
    val animationsEnabled = LocalComponent.current.animationConfiguration.isEnabledAsState()
    val duration = duration.observedValue()
    val animationPhase = rememberAnimatedTextGradientPhase(
        animationKey = this,
        durationMillis = duration,
        animationsEnabled = animationsEnabled && duration > 0L,
    )
    return when (val gradient = gradient) {
        is DivStaticTextGradient.Linear -> gradient.value.observeLinearGradient(animationPhase)
        is DivStaticTextGradient.Radial -> gradient.value.observeRadialGradient(animationPhase)
    }
}

@Composable
private fun rememberAnimatedTextGradientPhase(
    animationKey: Any,
    durationMillis: Long,
    animationsEnabled: Boolean,
): Float? {
    var phase by remember(animationKey) { mutableFloatStateOf(STATIC_ANIMATION_PHASE) }
    LaunchedEffect(animationKey, animationsEnabled, durationMillis) {
        if (!animationsEnabled) {
            phase = STATIC_ANIMATION_PHASE
            return@LaunchedEffect
        }
        while (true) {
            withFrameMillis { frameTimeMillis ->
                phase = AnimatedGradientMath.phase(frameTimeMillis, durationMillis)
            }
        }
    }
    return phase.takeIf { animationsEnabled }
}

private const val STATIC_ANIMATION_PHASE = 0f
