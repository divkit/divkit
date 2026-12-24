package com.yandex.div.internal.widget.tabs

import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.OrientationHelper
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.yandex.div.core.util.isLayoutRtl
import com.yandex.div.core.view2.divs.pager.DivPagerSmoothScroller
import com.yandex.div.internal.view.onPreDrawListener
import kotlin.math.abs

internal class TabsSmoothScrollController(
    private val host: View,
    private val viewPager: ViewPager2,
    private val recyclerView: RecyclerView,
) {

    private var smoothScroller: DivPagerSmoothScroller? = null
    private var pendingInstantTarget: Int? = null
    private val instantTransitionListener = onPreDrawListener {
        val target = pendingInstantTarget ?: return@onPreDrawListener
        if (viewPager.currentItem != target || completelyVisibleItem() == target) {
            clearPendingInstantTarget()
        }
    }

    init {
        host.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                if (pendingInstantTarget != null) {
                    view.viewTreeObserver.addOnPreDrawListener(instantTransitionListener)
                }
            }

            override fun onViewDetachedFromWindow(view: View) {
                // RecyclerView keeps the pending scroll position while detached.
                view.viewTreeObserver.removeOnPreDrawListener(instantTransitionListener)
            }
        })
    }

    fun scrollToItem(position: Int, duration: Int?) {
        val scrollDuration = if (duration == null && recyclerView.childCount == 0) {
            0
        } else {
            duration
        }
        val useDefaultScroll = scrollDuration == null || scrollDuration == 0
        if (useDefaultScroll && smoothScroller?.isRunning != true && !recyclerView.isComputingLayout) {
            // Tab runtimes must switch before subsequent actions, including before attach.
            setCurrentItem(
                position, scrollDuration == null && shouldAnimateDefaultScroll(position),
            )
            return
        }
        val scroller = smoothScroller ?: DivPagerSmoothScroller(
            viewPager, recyclerView, ::shouldAnimateDefaultScroll, ::setCurrentItem,
        ).also {
            smoothScroller = it
        }
        scroller.scrollTo(position, scrollDuration)
    }

    private fun shouldAnimateDefaultScroll(position: Int): Boolean {
        if (recyclerView.childCount == 0 || pendingInstantTarget != null) {
            return false
        }
        // Match ViewPager2's bounded target before checking its long-jump branch.
        val target = boundedTarget(position) ?: return false
        if (target == viewPager.currentItem) {
            return true
        }
        // An immediate return to the visible page can leave ViewPager2 reporting SETTLING.
        val isSettling = recyclerView.scrollState == RecyclerView.SCROLL_STATE_SETTLING ||
            recyclerView.layoutManager?.isSmoothScrolling == true
        if (isSettling) {
            return false
        }
        // ViewPager2 posts an unowned Runnable for jumps beyond three pages.
        return abs(target - getScrollPosition()) <= MAX_NATIVE_ANIMATED_PAGE_DISTANCE
    }

    private fun setCurrentItem(position: Int, smoothScroll: Boolean) {
        if (!smoothScroll) {
            rememberInstantTarget(position)
        }
        viewPager.setCurrentItem(position, smoothScroll)
    }

    private fun rememberInstantTarget(position: Int) {
        val target = boundedTarget(position) ?: return
        if (target == viewPager.currentItem && viewPager.scrollState == ViewPager2.SCROLL_STATE_IDLE) {
            return
        }
        // ViewPager2 dispatches selection before RecyclerView lays out the target.
        if (pendingInstantTarget == null && host.isAttachedToWindow) {
            host.viewTreeObserver.addOnPreDrawListener(instantTransitionListener)
        }
        pendingInstantTarget = target
    }

    private fun boundedTarget(position: Int): Int? {
        val itemCount = viewPager.adapter?.itemCount ?: return null
        return if (itemCount > 0) position.coerceIn(0, itemCount - 1) else null
    }

    private fun completelyVisibleItem(): Int =
        (recyclerView.layoutManager as LinearLayoutManager).findFirstCompletelyVisibleItemPosition()

    fun clearPendingInstantTarget() {
        if (pendingInstantTarget != null) {
            pendingInstantTarget = null
            host.viewTreeObserver.removeOnPreDrawListener(instantTransitionListener)
        }
    }

    private fun getScrollPosition(): Double {
        if (viewPager.scrollState == ViewPager2.SCROLL_STATE_IDLE) {
            return viewPager.currentItem.toDouble()
        }
        val manager = recyclerView.layoutManager as LinearLayoutManager
        val position = manager.findFirstVisibleItemPosition()
        val page = manager.findViewByPosition(position) ?: return RecyclerView.NO_POSITION.toDouble()
        val helper = OrientationHelper.createHorizontalHelper(manager)
        val start = helper.getDecoratedStart(page) - helper.startAfterPadding
        val offset = if (viewPager.isLayoutRtl()) {
            start
        } else {
            -start
        }
        val size = helper.getDecoratedMeasurement(page)
        val fraction = if (size == 0) {
            0f
        } else {
            offset.toFloat() / size
        }
        return position + fraction.toDouble()
    }

    fun cancelScroll() {
        smoothScroller?.cancel()
        recyclerView.stopScroll()
        clearPendingInstantTarget()
    }

    fun onTouchDown() {
        smoothScroller?.cancel()
    }

    fun release() {
        smoothScroller?.dispose()
        smoothScroller = null
        clearPendingInstantTarget()
    }

    private companion object {
        const val MAX_NATIVE_ANIMATED_PAGE_DISTANCE = 3
    }
}
