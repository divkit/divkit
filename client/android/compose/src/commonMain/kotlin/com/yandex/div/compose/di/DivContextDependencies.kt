package com.yandex.div.compose.di

import coil3.ImageLoader
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.animation.AnimationConfiguration
import com.yandex.div.compose.focus.InputFocus
import com.yandex.div.compose.font.FontFamilyProvider
import com.yandex.div.compose.font.LineMetricsCache
import com.yandex.div.compose.images.ImagePreviewDecoder
import com.yandex.div.compose.images.ImageRequestFactory
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.compose.views.slider.SliderTextPainterFactory

internal interface DivContextDependencies {

    val animationConfiguration: AnimationConfiguration
    val debugConfiguration: DivDebugConfiguration
    val fontFamilyProvider: FontFamilyProvider
    val imageLoader: ImageLoader
    val imagePreviewDecoder: ImagePreviewDecoder
    val imageRequestFactory: ImageRequestFactory
    val inputFocus: InputFocus
    val lineMetricsCache: LineMetricsCache
    val reporter: DivReporter
    val sliderTextPainterFactory: SliderTextPainterFactory
}
