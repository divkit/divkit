package com.yandex.div.compose.extensions.shine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.di.handleActions
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.extensions.DivExtensionEnvironment
import com.yandex.div.compose.extensions.DivExtensionHandler
import com.yandex.div.compose.views.DivVisibilityState
import com.yandex.div.compose.views.observeDivVisibility
import com.yandex.div.internal.extensions.ShineExtensionParams
import com.yandex.div.json.ParsingErrorLogger
import com.yandex.div.render.common.shine.ShineGeometry
import com.yandex.div2.Div
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * A [DivExtensionHandler] that draws an animated shine over an `image` element
 * once the image or its preview is shown.
 *
 * @param isPaused the animation is paused while the value is `true`.
 */
public class ShineExtensionHandler(
    private val isPaused: StateFlow<Boolean> = MutableStateFlow(false),
) : DivExtensionHandler {

    @Composable
    override fun Content(
        modifier: Modifier,
        environment: DivExtensionEnvironment,
        content: @Composable (modifier: Modifier) -> Unit
    ) {
        val data = environment.data
        if (data !is Div.Image) {
            environment.reportError("Extension shine can be applied for images only.")
            content(modifier)
            return
        }
        val hasContent = LocalDivViewContext.current.component.imageStateStorage
            .hasContent(data.value)
        content(modifier.shine(environment, hasContent))
    }

    @Composable
    private fun Modifier.shine(
        environment: DivExtensionEnvironment,
        hasContent: Boolean,
    ): Modifier {
        val paramsJson = environment.extension.params
        val params = remember(paramsJson) {
            ShineExtensionParams.fromJson(
                ParsingErrorLogger { environment.reporter.reportError(it) },
                paramsJson,
            )
        }
        val config = params.observedConfig(environment)
        val component = LocalComponent.current
        val onCycleStart by rememberUpdatedState {
            component.handleActions(params.onCycleStartActions, DivActionSource.EXTERNAL)
        }
        val hostPaused = isPaused.collectAsState()
        val visibility = remember { DivVisibilityState() }
        val paused = remember(hostPaused) {
            derivedStateOf {
                visibility.invalidation
                hostPaused.value || visibility.currentVisibility() == false
            }
        }
        val progress = remember { mutableFloatStateOf(0f) }

        LaunchedEffect(config, hasContent, environment.animationsEnabled) {
            progress.floatValue = 0f
            if (hasContent && config.isEnabled && environment.animationsEnabled) {
                config.animate(paused, { onCycleStart() }) { progress.floatValue = it }
            }
        }

        val modifier = observeDivVisibility(visibility)
        if (!hasContent || config.colorStops.size < 2) {
            return modifier
        }
        return modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val geometry = ShineGeometry(ShineGeometry.gradientAngle(config.angle))
                val brush = geometry.gradientEndpoints(size.width, size.height) { x0, y0, x1, y1 ->
                    Brush.linearGradient(
                        colorStops = config.colorStops.toTypedArray(),
                        start = Offset(x0, y0),
                        end = Offset(x1, y1),
                    )
                }
                onDrawWithContent {
                    drawContent()
                    geometry.offset(size.width, size.height, progress.floatValue) { x, y ->
                        translate(x, y) {
                            drawRect(
                                brush = brush,
                                topLeft = Offset(-x, -y),
                                size = size,
                                blendMode = BlendMode.SrcAtop,
                            )
                        }
                    }
                }
            }
    }
}

@Composable
private fun ShineExtensionParams.observedConfig(environment: DivExtensionEnvironment): ShineConfig {
    val colors = colors.observedValue()
    val locations = locations.observedValue()
    val sizesMatch = colors.size == locations.size
    if (!sizesMatch) {
        environment.reportError(
            "shine extension: location and color lists must have same size. " +
                "Actual: ${locations.size} != ${colors.size}"
        )
    }
    return ShineConfig(
        isEnabled = isEnabled.observedValue() && sizesMatch,
        colorStops = if (sizesMatch) {
            locations.zip(colors) { location, color -> location.toFloat() to Color(color) }
        } else {
            emptyList()
        },
        angle = angle.observedValue(),
        durationMillis = duration.observedValue().coerceAtLeast(1),
        repeatDelayMillis = repeatDelay.observedValue(),
        startDelayMillis = startDelay.observedValue(),
        cycleCount = maxViews.observedValue(),
    )
}
