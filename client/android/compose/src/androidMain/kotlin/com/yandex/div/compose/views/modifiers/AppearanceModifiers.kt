package com.yandex.div.compose.views.modifiers

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedFloatValue
import com.yandex.div.compose.images.rememberState
import com.yandex.div.compose.utils.applyIf
import com.yandex.div.compose.utils.applyIfNotNull
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivBorder
import com.yandex.div.model.DivImage
import com.yandex.div.model.DivVisibility

@Composable
internal fun Modifier.appearance(
    data: DivBase,
    visibility: DivVisibility,
    border: DivBorder? = data.border,
    alphaOverride: Float? = null,
): Modifier {
    val alpha = alphaOverride ?: if (visibility == DivVisibility.VISIBLE) {
        data.alpha.observedFloatValue()
    } else {
        0f
    }
    if (data is DivImage && data.appearanceAnimation != null && visibility == DivVisibility.VISIBLE) {
        val animation = LocalComponent.current.imageStateStorage
            .rememberState(data)
            .appearanceAnimation
        return applyIfNotNull(border) { borderShadow(it) { animation.alpha(alpha) } }
            .graphicsLayer {
                this.alpha = animation.alpha(alpha)
                clip = this.alpha < 1f
            }
            .applyIfNotNull(border) { borderStrokeAndClip(it) }
    }
    return applyIfNotNull(border) { borderShadow(it, alpha) }
        .applyIf(alpha < 1f) { alpha(alpha) }
        .applyIfNotNull(border) { borderStrokeAndClip(it) }
}
