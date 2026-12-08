package com.yandex.div.render.common.shine

import com.yandex.div.core.annotations.InternalApi
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

private const val QUARTER_TURN_DEGREES = 90
private const val QUARTERS = 4

@InternalApi
public class ShineGeometry(gradientAngle: Double) {

    @PublishedApi
    internal val quadrant: Int = (gradientAngle.toInt() + QUARTER_TURN_DEGREES / 2)
        .mod(QUARTER_TURN_DEGREES * QUARTERS) / QUARTER_TURN_DEGREES

    @PublishedApi
    internal val isVertical: Boolean = quadrant % 2 == 1

    private val rotationRadians = (gradientAngle - quadrant * QUARTER_TURN_DEGREES) * PI / 180

    @PublishedApi
    internal val tan: Float = abs(tan(rotationRadians)).toFloat()

    @PublishedApi
    internal val cos: Float = cos(rotationRadians).toFloat()

    @PublishedApi
    internal val sin: Float = sin(rotationRadians).toFloat()

    public inline fun <R> gradientEndpoints(
        width: Float,
        height: Float,
        consumer: (startX: Float, startY: Float, endX: Float, endY: Float) -> R,
    ): R {
        val centerX = width / 2f
        val centerY = height / 2f
        val endX = if (isVertical) 0f else width
        val endY = if (isVertical) height else 0f
        return consumer(
            centerX - centerX * cos + centerY * sin,
            centerY - centerX * sin - centerY * cos,
            centerX + (endX - centerX) * cos - (endY - centerY) * sin,
            centerY + (endX - centerX) * sin + (endY - centerY) * cos,
        )
    }

    public inline fun <R> offset(
        width: Float,
        height: Float,
        progress: Float,
        consumer: (x: Float, y: Float) -> R,
    ): R {
        val travel = if (isVertical) height + tan * width else width + tan * height
        val start = if (quadrant < 2) -travel else travel
        val offset = start - 2 * start * progress
        val x = if (isVertical) 0f else offset
        val y = if (isVertical) offset else 0f
        return consumer(x * cos - y * sin, x * sin + y * cos)
    }

    public companion object {
        public fun gradientAngle(angle: Double): Double = QUARTER_TURN_DEGREES - angle
    }
}
