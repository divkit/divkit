package com.yandex.div.compose.views.pager

import com.yandex.div.render.common.pager.PagerItemWindow

/**
 * Receives every page the pager settles on, starting with the initial one.
 */
internal fun interface PagerPageListener {
    fun onPageSettled(itemWindow: PagerItemWindow, rawPage: Int)
}
