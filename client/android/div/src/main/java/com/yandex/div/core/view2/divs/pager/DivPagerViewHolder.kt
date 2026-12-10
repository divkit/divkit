package com.yandex.div.core.view2.divs.pager

import com.yandex.div.core.util.doOnEveryDetach
import com.yandex.div.core.view2.Div2View
import com.yandex.div.core.view2.DivBinder
import com.yandex.div.core.view2.DivViewCreator
import com.yandex.div.core.view2.divs.DivCollectionViewHolder
import com.yandex.div.internal.KLog
import com.yandex.div.internal.core.DivBlock

internal class DivPagerViewHolder(
    private val pageLayout: DivPagerPageLayout,
    divBinder: DivBinder,
    viewCreator: DivViewCreator,
    private val divView: Div2View,
    private val isHorizontal: () -> Boolean,
) : DivCollectionViewHolder(pageLayout, divBinder, viewCreator, divView) {

    init {
        itemView.doOnEveryDetach { view ->
            val divBlock = oldDivBlock ?: return@doOnEveryDetach
            divView.div2Component.visibilityActionTracker
                .startTrackingViewsHierarchy(view, divBlock.div, divBlock.expressionResolver, divView)
        }
    }

    override fun bind(divBlock: DivBlock, position: Int) {
        super.bind(divBlock, position)
        updatePageLayout(divBlock)
    }

    fun updatePageLayout(divBlock: DivBlock) {
        val div = divBlock.div.value()
        val resolver = divBlock.expressionResolver
        val gravity = pageLayout.getChildGravity(
            div.alignmentHorizontal?.evaluate(resolver),
            div.alignmentVertical?.evaluate(resolver),
        )
        pageLayout.updateChildGravity(gravity)
    }

    fun refreshPageAlignment() {
        val divBlock = oldDivBlock ?: return
        updatePageLayout(divBlock)
    }

    fun applyTranslation(translation: Float) {
        if (isHorizontal()) {
            itemView.translationX = translation
        } else {
            itemView.translationY = translation
        }
    }

    override fun logReuseError() = KLog.d(TAG) { "Pager holder reuse failed" }

    companion object {
        const val TAG = "DivPagerViewHolder"
    }
}
