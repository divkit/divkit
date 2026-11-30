package com.yandex.div.core.view2.divs.pager

import com.yandex.div2.DivPager.ItemAlignment
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sign

internal class DivPagerPageOffsetProvider(
    private val parentSize: Int,
    private val itemSpacing: Float,
    private val pageSizeProvider: DivPagerPageSizeProvider,
    private val paddings: DivPagerPaddingsHolder,
    private val infiniteScroll: Boolean,
    private val adapter: DivPagerAdapter,
    private val alignment: ItemAlignment,
) {

    fun getPageOffset(position: Float, pagePosition: Int, isOverlap: Boolean) =
        getOffset(position, pagePosition) - getInitialOffset(position, pagePosition, isOverlap)

    private fun getOffset(position: Float, pagePosition: Int): Float {
        if (position == 0f) return 0f
        var pagePos = pagePosition
        var size = 0f
        val sign = position.sign.toInt()
        for (i in 1 .. abs(position).toInt()) {
            size += getOnePositionOffset(pagePos, sign)
            pagePos -= sign
        }
        return size + position.frac.let { if (it > 0) it * getOnePositionOffset(pagePos, sign) else 0f }
    }

    private fun getOnePositionOffset(position: Int, sign: Int): Float {
        val prev = pageSizeProvider.getPrevNeighbourSize(if (sign > 0) position else position + 1) ?: return 0f
        val next = pageSizeProvider.getNextNeighbourSize(if (sign > 0) position - 1 else position) ?: return 0f
        return (prev + next - itemSpacing) * sign
    }

    private fun getInitialOffset(position: Float, pagePosition: Int, isOverlap: Boolean): Float {
        if (isOverlap) return 0f

        val prevActivePage = pagePosition - ceil(position).toInt()
        val nextActivePage = pagePosition - floor(position).toInt()
        val isContentSmaller = contentIsSmallerThanPager(prevActivePage, nextActivePage)
        if (isContentSmaller == true) {
            return getOffsetForSmallContent(position, prevActivePage, nextActivePage)
        }

        val edgeOffset = if (infiniteScroll) {
            0f
        } else {
            getStartOffset(position, prevActivePage, nextActivePage).takeIf { it != 0f }
                ?: getEndOffset(position, prevActivePage, nextActivePage)
        }
        if (edgeOffset == 0f && isContentSmaller == null) {
            return getOffsetForSmallContent(position, prevActivePage, nextActivePage)
        }
        return edgeOffset
    }

    private fun getStartOffset(position: Float, prevActivePage: Int, nextActivePage: Int): Float {
        if (alignment == ItemAlignment.START) return 0f

        val part = if (position <= 0) position.frac else position.fracInverted
        val startOffset = getInitialStartOffset(prevActivePage, nextActivePage, part)
        if (startOffset == 0f) return 0f

        var prevItemsSize = pageSizeProvider.getItemSize(prevActivePage)?.let { it * part } ?: return 0f
        if (prevItemsSize.biggerThan(startOffset)) return 0f

        for (i in prevActivePage - 1 downTo 0) {
            prevItemsSize += pageSizeProvider.getItemSize(i)?.let { it + itemSpacing } ?: return 0f
            if (prevItemsSize.biggerThan(startOffset)) return 0f
        }

        return prevItemsSize - startOffset
    }

    private fun getEndOffset(position: Float, prevActivePage: Int, nextActivePage: Int): Float {
        if (alignment == ItemAlignment.END) return 0f

        val prevActiveItemNeighbourSize = pageSizeProvider.getNextNeighbourSize(prevActivePage) ?: return 0f
        val nextActiveItemNeighbourSize = pageSizeProvider.getNextNeighbourSize(nextActivePage) ?: return 0f
        val part = if (position > 0) position.frac else position.fracInverted
        val endOffset = prevActiveItemNeighbourSize * part + nextActiveItemNeighbourSize * (1 - part) - paddings.end
        if (endOffset == 0f) return 0f

        var nextItemsSize = pageSizeProvider.getItemSize(nextActivePage)?.let { it * part } ?: return 0f
        if (nextItemsSize.biggerThan(endOffset)) return 0f

        for (i in nextActivePage + 1 until adapter.itemCount) {
            nextItemsSize += pageSizeProvider.getItemSize(i)?.let { it + itemSpacing } ?: return 0f
            if (nextItemsSize.biggerThan(endOffset)) return 0f
        }

        return endOffset - nextItemsSize
    }

    private val Float.frac get() = abs(this).let { it - floor(it) }

    private val Float.fracInverted get() = frac.let { if (it > 0) 1 - it else 0f }

    private fun Float.biggerThan(maxOffset: Float) = this >= abs(maxOffset)

    private fun contentIsSmallerThanPager(prevActivePage: Int, nextActivePage: Int): Boolean? {
        val space = parentSize - paddings.start - paddings.end
        var itemsSize = pageSizeProvider.getItemSize(prevActivePage) ?: return true
        if (itemsSize >= space) return false

        if (prevActivePage != nextActivePage) {
            itemsSize += itemSpacing + (pageSizeProvider.getItemSize(nextActivePage) ?: return true)
            if (itemsSize >= space) return false
        }

        val prevPages = getKnownPagesSize(prevActivePage - 1 downTo 0)
        val nextPages = getKnownPagesSize(nextActivePage + 1 until adapter.itemCount)
        return when {
            itemsSize + prevPages.size + nextPages.size >= space -> false
            prevPages.hasUnknownPages || nextPages.hasUnknownPages -> null
            else -> true
        }
    }

    private fun getKnownPagesSize(pages: IntProgression): KnownPagesSize {
        var size = 0f
        for (page in pages) {
            val pageSize = pageSizeProvider.getItemSize(page)
                ?: return KnownPagesSize(size, hasUnknownPages = true)
            size += itemSpacing + pageSize
        }
        return KnownPagesSize(size, hasUnknownPages = false)
    }

    private class KnownPagesSize(val size: Float, val hasUnknownPages: Boolean)

    private fun getOffsetForSmallContent(position: Float, prevActivePage: Int, nextActivePage: Int): Float {
        val part = if (position <= 0) position.frac else position.fracInverted
        var prevItemsSize = pageSizeProvider.getItemSize(prevActivePage)?.let { it * part } ?: return 0f
        for (i in prevActivePage - 1 downTo 0) {
            prevItemsSize += pageSizeProvider.getItemSize(i)?.let { it + itemSpacing } ?: return 0f
        }

        return prevItemsSize - getInitialStartOffset(prevActivePage, nextActivePage, part)
    }

    private fun getInitialStartOffset(prevActivePage: Int, nextActivePage: Int, part: Float): Float {
        val prevActiveItemNeighbourSize = pageSizeProvider.getPrevNeighbourSize(prevActivePage) ?: return 0f
        val nextActiveItemNeighbourSize = pageSizeProvider.getPrevNeighbourSize(nextActivePage) ?: return 0f
        return prevActiveItemNeighbourSize * (1 - part) + nextActiveItemNeighbourSize * part - paddings.start
    }
}
