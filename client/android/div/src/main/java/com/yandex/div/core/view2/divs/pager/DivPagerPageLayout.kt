package com.yandex.div.core.view2.divs.pager

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.Gravity
import android.view.View
import androidx.core.view.isEmpty
import androidx.core.view.isVisible
import com.yandex.div.core.util.evaluateGravity
import com.yandex.div.core.view2.divs.drawShadow
import com.yandex.div.core.widget.DivViewWrapper
import com.yandex.div.core.widget.isUnspecified
import com.yandex.div.core.widget.makeUnspecifiedSpec
import com.yandex.div.internal.widget.DivLayoutParams
import com.yandex.div2.DivAlignmentHorizontal
import com.yandex.div2.DivAlignmentVertical
import com.yandex.div2.DivPager.ItemAlignment

@SuppressLint("ViewConstructor")
internal class DivPagerPageLayout(
    context: Context,
    private val isHorizontal: () -> Boolean,
    private val isWrapContentAlongCrossAxis: () -> Boolean,
    private val crossAxisAlignment: () -> ItemAlignment,
) : DivViewWrapper(context) {

    private var verticalPageExtraWidth = 0
    private var measuredHorizontal = isHorizontal()

    private val childGravity: Int
        get() = (child?.layoutParams as? DivLayoutParams)?.gravity
            ?: DivLayoutParams.DEFAULT_GRAVITY

    init {
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    }

    fun getChildGravity(
        horizontal: DivAlignmentHorizontal?,
        vertical: DivAlignmentVertical?,
    ): Int {
        return if (isHorizontal()) {
            val fallback = when (crossAxisAlignment()) {
                ItemAlignment.START -> DivAlignmentVertical.TOP
                ItemAlignment.CENTER -> DivAlignmentVertical.CENTER
                ItemAlignment.END -> DivAlignmentVertical.BOTTOM
            }
            evaluateGravity(horizontal, vertical ?: fallback)
        } else {
            val fallback = when (crossAxisAlignment()) {
                ItemAlignment.START -> DivAlignmentHorizontal.START
                ItemAlignment.CENTER -> DivAlignmentHorizontal.CENTER
                ItemAlignment.END -> DivAlignmentHorizontal.END
            }
            evaluateGravity(horizontal ?: fallback, vertical)
        }
    }

    fun updateChildGravity(gravity: Int) {
        val params = child?.layoutParams as? DivLayoutParams ?: return
        if (params.gravity == gravity && measuredHorizontal == isHorizontal()) return

        params.gravity = gravity
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // When the page cross size is equal to MATCH_PARENT or WRAP_CONTENT_CONSTRAINED,
        // the page must be the size of a pager minus padding,
        // otherwise the page size should be enough for its own content regardless of the current pager height
        val isHorizontal = isHorizontal()
        measuredHorizontal = isHorizontal
        if (isEmpty()) {
            verticalPageExtraWidth = 0
            applyCrossAxisOffset(isHorizontal, 0)
            return super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
        val lp = getChildAt(0).layoutParams
        if (isHorizontal) {
            minimumHeight = getMinimumSize(heightMeasureSpec)
        } else {
            minimumWidth = getMinimumSize(widthMeasureSpec)
        }
        val widthSpec = getSpec(lp.width, widthMeasureSpec, isHorizontal)
        val heightSpec = getSpec(lp.height, heightMeasureSpec, !isHorizontal)
        super.onMeasure(widthSpec, heightSpec)
        val crossAxisSpec = if (isHorizontal) heightMeasureSpec else widthMeasureSpec
        val crossAxisSize = if (isHorizontal) measuredHeight else measuredWidth
        val extraSpace = if (isWrapContentAlongCrossAxis() || isUnspecified(crossAxisSpec)) {
            0
        } else {
            MeasureSpec.getSize(crossAxisSpec) - crossAxisSize
        }
        verticalPageExtraWidth = if (isHorizontal) 0 else extraSpace
        val offset = getCrossAxisOffset(extraSpace, childGravity, isHorizontal)
        applyCrossAxisOffset(isHorizontal, offset)
    }

    override fun onRtlPropertiesChanged(layoutDirection: Int) {
        super.onRtlPropertiesChanged(layoutDirection)
        if (verticalPageExtraWidth < 0 && !isHorizontal()) {
            translationX = getCrossAxisOffset(
                extraSpace = verticalPageExtraWidth,
                gravity = childGravity,
                isHorizontal = false,
                layoutDirection = layoutDirection,
            ).toFloat()
        }
    }

    private fun getCrossAxisOffset(
        extraSpace: Int,
        gravity: Int,
        isHorizontal: Boolean,
        layoutDirection: Int = this.layoutDirection,
    ): Int {
        if (extraSpace >= 0) return 0
        // Keep the measured wrapper large enough for its child so page clipping stays unchanged.
        if (isHorizontal) {
            return when (gravity and Gravity.VERTICAL_GRAVITY_MASK) {
                Gravity.CENTER_VERTICAL -> extraSpace / 2
                Gravity.BOTTOM -> extraSpace
                else -> 0
            }
        }
        val absoluteGravity = Gravity.getAbsoluteGravity(gravity, layoutDirection)
        val offset = when (absoluteGravity and Gravity.HORIZONTAL_GRAVITY_MASK) {
            Gravity.CENTER_HORIZONTAL -> extraSpace / 2
            Gravity.RIGHT -> extraSpace
            else -> 0
        }
        // LinearLayoutManager lays out vertical pages from the right in RTL.
        return if (layoutDirection == LAYOUT_DIRECTION_RTL) offset - extraSpace else offset
    }

    private fun applyCrossAxisOffset(isHorizontal: Boolean, offset: Int) {
        if (isHorizontal) {
            translationY = offset.toFloat()
        } else {
            translationX = offset.toFloat()
        }
    }

    private fun getMinimumSize(parentSpec: Int) = if (isUnspecified(parentSpec)) 0 else MeasureSpec.getSize(parentSpec)

    override fun drawChild(canvas: Canvas, child: View?, drawingTime: Long): Boolean {
        if (child != null && child.isVisible) {
            child.drawShadow(canvas)
        }
        return super.drawChild(canvas, child, drawingTime)
    }

    private fun getSpec(size: Int, parentSpec: Int, alongScrollAxis: Boolean): Int {
        return when {
            alongScrollAxis -> parentSpec
            size == LayoutParams.MATCH_PARENT -> parentSpec
            size == DivLayoutParams.WRAP_CONTENT_CONSTRAINED -> parentSpec
            else -> makeUnspecifiedSpec()
        }
    }
}
