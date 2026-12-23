package com.yandex.div.compose.views.background

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yandex.div.compose.expressions.observedColorValue
import com.yandex.div.compose.utils.gradient.observeLinearGradient
import com.yandex.div.compose.utils.gradient.observeRadialGradient
import com.yandex.div.model.DivBackground
import com.yandex.div.model.DivBase

@Composable
internal fun Modifier.background(data: DivBase, isFocused: Boolean): Modifier {
    val backgrounds = data.focus?.background?.takeIf { isFocused && it.isNotEmpty() }
        ?: data.background
    var modifier = this
    backgrounds.orEmpty().forEach {
        modifier = modifier.background(it)
    }
    return modifier
}

@Composable
private fun Modifier.background(background: DivBackground): Modifier {
    when (background) {
        is DivBackground.Solid ->
            return background(background.value.color.observedColorValue())

        is DivBackground.Image ->
            return imageBackground(background.value)

        is DivBackground.NinePatch ->
            return ninePatchBackground(background.value)

        is DivBackground.LinearGradient ->
            background.value.observeLinearGradient()?.let {
                return background(it)
            }

        is DivBackground.RadialGradient ->
            background.value.observeRadialGradient()?.let {
                return background(it)
            }
    }

    return this
}
