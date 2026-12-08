package com.yandex.div.compose.patch

import android.os.Handler
import android.view.View

internal object AndroidPatchLayoutObserver : PatchLayoutObserver<View> {
    override fun observe(host: View, onLayoutApplied: () -> Unit): AutoCloseable =
        PatchLayoutListener(host, onLayoutApplied).also { it.start() }
}

private class PatchLayoutListener(
    private val view: View,
    private var completion: (() -> Unit)?,
) : AutoCloseable, View.OnAttachStateChangeListener {

    private var layoutListener: View.OnLayoutChangeListener? = null
    private var handler: Handler? = null

    private val dispatch = Runnable {
        val onLayoutApplied = completion ?: return@Runnable
        close()
        onLayoutApplied()
    }

    fun start() {
        view.addOnAttachStateChangeListener(this)
        if (view.isAttachedToWindow) onViewAttachedToWindow(view)
    }

    override fun onViewAttachedToWindow(v: View) {
        if (completion == null || layoutListener != null || handler != null) return

        lateinit var listener: View.OnLayoutChangeListener
        listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            // View may still call a listener removed during the current layout dispatch.
            if (layoutListener === listener) {
                removeLayoutListener()
                // Lazy children can queue effects during measure. Deliver after the traversal.
                handler = v.handler
                handler?.post(dispatch)
            }
        }
        layoutListener = listener
        v.addOnLayoutChangeListener(listener)
        v.requestLayout()
    }

    override fun onViewDetachedFromWindow(v: View) {
        cancelScheduledCallback()
    }

    override fun close() {
        completion = null
        view.removeOnAttachStateChangeListener(this)
        cancelScheduledCallback()
    }

    private fun cancelScheduledCallback() {
        removeLayoutListener()
        handler?.removeCallbacks(dispatch)
        handler = null
    }

    private fun removeLayoutListener() {
        layoutListener?.let(view::removeOnLayoutChangeListener)
        layoutListener = null
    }
}
