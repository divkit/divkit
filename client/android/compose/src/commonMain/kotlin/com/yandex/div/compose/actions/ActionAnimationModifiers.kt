package com.yandex.div.compose.actions

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.TweenSpec
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import com.yandex.div.compose.expressions.observedFloatValue
import com.yandex.div.compose.utils.observedAnimationSpec
import com.yandex.div.compose.utils.reportError
import com.yandex.div.model.DivAnimation
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun Modifier.actionAnimation(
    animation: DivAnimation,
    animationName: DivAnimation.Name,
    interactionSource: MutableInteractionSource,
): Modifier {
    return when (animationName) {
        DivAnimation.Name.FADE,
        DivAnimation.Name.SCALE -> {
            val pressed by interactionSource.collectIsPressedAsState()
            val scale = animationName == DivAnimation.Name.SCALE
            val target = when {
                !pressed -> 1f
                scale -> animation.endValue.observedFloatValue(0.95f).coerceAtLeast(0f)
                else -> animation.endValue.observedFloatValue(0.6f).coerceIn(0f, 1f)
            }
            then(PressAnimationElement(scale, target, animation.observedAnimationSpec()))
        }

        DivAnimation.Name.NATIVE ->
            indication(interactionSource = interactionSource, indication = ripple())

        DivAnimation.Name.SET,
        DivAnimation.Name.TRANSLATE -> {
            reportError("Animation not supported: $animationName")
            this
        }

        DivAnimation.Name.NO_ANIMATION -> this
    }
}

private data class PressAnimationElement(
    val scale: Boolean,
    val target: Float,
    val spec: TweenSpec<Float>,
) : ModifierNodeElement<PressAnimationNode>() {
    override fun create() = PressAnimationNode(this)

    override fun update(node: PressAnimationNode) {
        node.update(this)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "pressAnimation"
        properties["target"] = target
        properties["scale"] = scale
    }
}

private class PressAnimationNode(
    private var element: PressAnimationElement,
) : Modifier.Node(), LayoutModifierNode {
    // The animation only changes the layer. Its presence is handled by invalidatePlacement().
    override val shouldAutoInvalidate: Boolean = false

    private var animation: Animatable<Float, AnimationVector1D>? = null
    private var job: Job? = null

    override fun onAttach() {
        animateToTarget()
    }

    override fun onDetach() {
        job?.cancel()
        job = null
        animation = null
    }

    fun update(next: PressAnimationElement) {
        val targetChanged = next.target != element.target || next.scale != element.scale
        if (next.scale != element.scale && animation != null) {
            job?.cancel()
            animation = null
            if (isAttached) invalidatePlacement()
        }
        element = next
        if (isAttached && targetChanged) animateToTarget()
    }

    private fun animateToTarget() {
        val target = element.target
        if (animation == null && target == 1f) return

        val value = animation ?: Animatable(1f).also {
            animation = it
            invalidatePlacement()
        }
        job = coroutineScope.launch {
            value.animateTo(target, element.spec)
            if (target == 1f && animation === value) {
                animation = null
                invalidatePlacement()
            }
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            val current = animation
            if (current == null) {
                placeable.place(0, 0)
            } else {
                placeable.placeWithLayer(0, 0) {
                    if (element.scale) {
                        scaleX = current.value
                        scaleY = current.value
                    } else {
                        alpha = current.value
                    }
                }
            }
        }
    }
}
