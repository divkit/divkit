// Copyright 2024 Yandex LLC. All rights reserved.

package com.yandex.div.shine

import android.animation.Animator
import android.animation.ValueAnimator
import android.animation.ValueAnimator.AnimatorUpdateListener
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.view.animation.AccelerateDecelerateInterpolator
import com.yandex.div.render.common.shine.ShineGeometry

/**
 * Drawable that draws animated [LinearGradient].
 */
class ShineDrawable(
    private var sourceBitmap: Bitmap? = null,
    initialConfig: Config,
    private val animationsEnabled: () -> Boolean = { true },
) : Drawable(), Animatable {
    var config: Config = initialConfig
        set(value) {
            field = value
            geometry = ShineGeometry(value.angle)
            updateShader(geometry)
            updateValueAnimator()
            invalidateSelf()
        }

    private val updateListener = AnimatorUpdateListener {
        if (callback == null) {
            valueAnimator.cancel()
        }
        invalidateSelf()
    }

    private val animatorListener = object: Animator.AnimatorListener {
        override fun onAnimationStart(p0: Animator) {
            config.onCycleActionPerformer()
        }
        override fun onAnimationRepeat(p0: Animator) {
            config.onCycleActionPerformer()
        }
        override fun onAnimationEnd(p0: Animator) = Unit
        override fun onAnimationCancel(p0: Animator) = Unit
    }

    private var geometry = ShineGeometry(initialConfig.angle)

    private val gradientPaint = Paint().apply {
        xfermode = PorterDuffXfermode(
            PorterDuff.Mode.SRC_ATOP
        )
        isAntiAlias = true
    }
    private val regularPaint = Paint()
    private val drawRect = RectF()
    private var valueAnimator: ValueAnimator = createValueAnimator()

    override fun start() {
        if (!config.enabled) return
        if (!animationsEnabled()) return
        if (valueAnimator.isStarted) return

        valueAnimator.start()
    }

    override fun stop() {
        valueAnimator.removeAllUpdateListeners()
        valueAnimator.removeAllListeners()
        valueAnimator.cancel()
    }

    fun resume() {
        if (!valueAnimator.isPaused) return
        valueAnimator.resume()
    }

    fun pause() {
        valueAnimator.pause()
    }

    override fun isRunning() = valueAnimator.isRunning

    public override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        drawRect.set(bounds)
        updateShader(geometry)
    }

    override fun draw(canvas: Canvas) {
        if (gradientPaint.shader == null) return
        sourceBitmap?.let { bitmap ->
            canvas.drawBitmap(bitmap, null, drawRect, regularPaint)
        }
        config.tintColor?.let { color ->
            canvas.drawColor(color, PorterDuff.Mode.SRC_ATOP)
        }
        val progress = valueAnimator.animatedValue as Float
        geometry.offset(drawRect.width(), drawRect.height(), progress) { x, y ->
            val saveCount = canvas.save()
            canvas.translate(x, y)
            canvas.drawRect(
                drawRect.left - x,
                drawRect.top - y,
                drawRect.right - x,
                drawRect.bottom - y,
                gradientPaint,
            )
            canvas.restoreToCount(saveCount)
        }
    }

    override fun setAlpha(alpha: Int) {
        // No-op
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        regularPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Suppress("DeprecatedCallableAddReplaceWith")
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int {
        return PixelFormat.TRANSPARENT
    }

    fun updateSourceBitmap(bitmap: Bitmap){
        sourceBitmap = bitmap
    }

    private fun updateValueAnimator() {
        stop()
        valueAnimator = createValueAnimator()
        start()
    }

    private fun updateShader(geometry: ShineGeometry) {
        val bounds = bounds
        val boundsWidth = bounds.width()
        val boundsHeight = bounds.height()
        if (boundsWidth == 0 || boundsHeight == 0) {
            return
        }
        if (config.colors.isEmpty() || config.locations.isEmpty()) return
        if (config.colors.size != config.locations.size) return
        gradientPaint.shader = geometry.gradientEndpoints(
            boundsWidth.toFloat(),
            boundsHeight.toFloat(),
        ) { x0, y0, x1, y1 ->
            LinearGradient(x0, y0, x1, y1, config.colors, config.locations, Shader.TileMode.CLAMP)
        }
    }

    private fun createValueAnimator(): ValueAnimator {
        val endValue = 1f + (config.repeatDelay / config.duration).toFloat()
        return ValueAnimator.ofFloat(0f, endValue).apply {
            interpolator = AccelerateDecelerateInterpolator()
            repeatMode = ValueAnimator.RESTART
            startDelay = config.startDelay
            duration = config.duration + config.repeatDelay
            repeatCount = config.repeatCount
            addUpdateListener(updateListener)
            addListener(animatorListener)
        }
    }

    /**
     * Configuration class for [ShineDrawable]
     */
    class Config(
        val enabled: Boolean,
        val colors: IntArray,
        val locations: FloatArray,
        val angle: Double,
        val duration: Long,
        val repeatDelay: Long,
        val startDelay: Long = 0,
        val repeatCount: Int = ValueAnimator.INFINITE,
        val tintColor: Int? = null,
        val onCycleActionPerformer: () -> Unit,
    )
}
