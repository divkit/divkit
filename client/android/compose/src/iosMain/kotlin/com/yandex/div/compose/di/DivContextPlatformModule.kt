@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.yandex.div.compose.di

import androidx.compose.runtime.Composable
import androidx.lifecycle.LifecycleOwner
import coil3.ComponentRegistry
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.network.NetworkClient
import com.yandex.div.compose.animation.AnimationConfiguration
import com.yandex.div.compose.font.FontFamilyFactory
import com.yandex.div.compose.font.LineMetricsMeasurer
import com.yandex.div.compose.images.KtorImageNetworkClient
import com.yandex.div.compose.images.PlatformImageLoaderConfiguration
import com.yandex.div.compose.network.NetworkRestorationController
import com.yandex.div.compose.network.NetworkRetryScheduler
import com.yandex.div.compose.tooltips.TooltipDrawObserver
import com.yandex.div.compose.tooltips.TooltipDrawObserverFactory
import com.yandex.div.render.common.animation.DivAnimationsEnabledProvider
import com.yandex.div.storage.InMemoryStoredValuesRepository
import com.yandex.div.storage.StoredValuesRepository
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import io.ktor.client.HttpClient
import kotlinx.cinterop.useContents
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIScreen
import kotlin.math.max

/**
 * iOS implementations of the platform interfaces of the common code.
 */
@BindingContainer
internal actual interface DivContextPlatformModule {

    @Binds
    fun bindImageNetworkClient(impl: KtorImageNetworkClient): NetworkClient

    @Binds
    fun bindNetworkRetryScheduler(impl: NetworkRestorationController): NetworkRetryScheduler

    companion object {
        @DivContextScope
        @Provides
        fun provideAnimationConfiguration(
            animationsEnabledProvider: DivAnimationsEnabledProvider,
        ): AnimationConfiguration = AnimationConfiguration(
            systemAnimationsEnabled = { !UIAccessibilityIsReduceMotionEnabled() },
            provider = animationsEnabledProvider,
        )

        @Provides
        fun provideLifecycleOwner(): LifecycleOwner? = null

        // TODO(DIVKIT-11457): bind the iOS FontFamilyFactory.
        @DivContextScope
        @Provides
        fun provideFontFamilyFactory(): FontFamilyFactory {
            return FontFamilyFactory { _, _, _ -> TODO("DIVKIT-11457") }
        }

        // TODO(DIVKIT-11457): bind the iOS LineMetricsMeasurer.
        @DivContextScope
        @Provides
        fun provideLineMetricsMeasurer(): LineMetricsMeasurer {
            return LineMetricsMeasurer { _, _ -> TODO("DIVKIT-11457") }
        }

        // TODO(DIVKIT-11459): bind IosImageLoaderConfiguration. Until then the loader has only
        // Coil's built-in decoders and no divkit-asset scheme.
        @DivContextScope
        @Provides
        fun provideImageLoaderConfiguration(): PlatformImageLoaderConfiguration {
            return object : PlatformImageLoaderConfiguration {
                override fun createImageLoaderBuilder(): ImageLoader.Builder {
                    return ImageLoader.Builder(PlatformContext.INSTANCE)
                }

                override fun applyComponents(builder: ComponentRegistry.Builder) = Unit
            }
        }

        // TODO(DIVKIT-11505): redraw tooltips with their anchors. Until then a tooltip keeps the
        // position it got when shown.
        @DivContextScope
        @Provides
        fun provideTooltipDrawObserverFactory(): TooltipDrawObserverFactory {
            return object : TooltipDrawObserverFactory {
                @Composable
                override fun rememberObserver(): TooltipDrawObserver = TooltipDrawObserver { {} }
            }
        }

        // TODO(DIVKIT-11500): keep stored values between launches.
        @DivContextScope
        @Provides
        fun provideStoredValuesRepository(): StoredValuesRepository = InMemoryStoredValuesRepository()

        // TODO(DIVKIT-11460): create the client with the Darwin engine. Until then the client
        // fails on the first network image: the module has no engine dependency.
        @DivContextScope
        @Provides
        fun provideHttpClient(): HttpClient = HttpClient()

        /**
         * The longest side of the main screen in pixels. It is zero in a process without a
         * screen, such as a unit test runner.
         */
        @DivContextScope
        @Provides
        @Named(Names.MAX_DISPLAY_SIZE)
        fun provideMaxDisplaySize(): Int {
            return UIScreen.mainScreen.nativeBounds.useContents {
                max(size.width, size.height).toInt()
            }
        }
    }
}
